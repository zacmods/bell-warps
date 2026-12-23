package com.bellwarps;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.bellwarps.network.BellWarpsPayloads;

public class BellWarps implements ModInitializer {
	public static final String MOD_ID = "bellwarps";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Bells a player has rung. Saved with the player's data and kept when they die. */
	public static final AttachmentType<List<BellWarp>> WARPS = AttachmentRegistry.create(
			id("warps"),
			builder -> builder
					.initializer(List::of)
					.persistent(BellWarp.CODEC.listOf())
					.copyOnDeath()
	);

	public static BellWarpsConfig config = new BellWarpsConfig();

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		config = BellWarpsConfig.load();
		BellWarpsPayloads.register();

		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
				return InteractionResult.PASS;
			}

			if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
				return InteractionResult.PASS;
			}

			BlockPos pos = hitResult.getBlockPos();

			if (!level.getBlockState(pos).is(Blocks.BELL) || !level.mayInteract(player, pos)) {
				return InteractionResult.PASS;
			}

			discover(serverPlayer, serverLevel, pos);

			if (player.isShiftKeyDown()) {
				// Sneak + use: open the menu instead of ringing.
				openMenu(serverPlayer, serverLevel.dimension().identifier(), pos);
				return InteractionResult.SUCCESS;
			}

			// Plain use: let the bell ring as normal.
			return InteractionResult.PASS;
		});

		ServerPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.OpenMenu.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			BlockPos nearby = WarpTeleporter.findNearbyOwnBell(player);

			if (!config.allowRemoteMenu && nearby == null) {
				player.sendOverlayMessage(Component.translatable("bellwarps.need_bell").withStyle(ChatFormatting.RED));
				return;
			}

			openMenu(player, player.level().dimension().identifier(), nearby);
		});

		ServerPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.Teleport.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			BellWarp warp = find(player, payload.dimension(), payload.pos());
			if (warp != null) WarpTeleporter.teleport(player, warp);
		});

		ServerPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.Rename.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			String name = BellWarp.sanitizeName(payload.name());
			if (name.isEmpty()) return;

			List<BellWarp> warps = new ArrayList<>(getWarps(player));

			for (int i = 0; i < warps.size(); i++) {
				if (warps.get(i).isAt(payload.dimension(), payload.pos())) {
					warps.set(i, warps.get(i).withName(name));
					setWarps(player, warps);
					player.sendOverlayMessage(Component.translatable("bellwarps.renamed", name).withStyle(ChatFormatting.GOLD));
					break;
				}
			}

			refreshMenu(player);
		});

		ServerPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.Remove.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			BellWarp warp = find(player, payload.dimension(), payload.pos());

			if (warp != null) {
				removeWarp(player, warp);
				player.sendOverlayMessage(Component.translatable("bellwarps.removed", warp.name()).withStyle(ChatFormatting.GRAY));
			}

			refreshMenu(player);
		});

		LOGGER.info("Bell Warps loaded");
	}

	// ---- Warp list helpers ----

	public static List<BellWarp> getWarps(ServerPlayer player) {
		return player.getAttachedOrCreate(WARPS);
	}

	public static void setWarps(ServerPlayer player, List<BellWarp> warps) {
		player.setAttached(WARPS, List.copyOf(warps));
	}

	public static BellWarp find(ServerPlayer player, Identifier dimension, BlockPos pos) {
		for (BellWarp warp : getWarps(player)) {
			if (warp.isAt(dimension, pos)) return warp;
		}

		return null;
	}

	public static void removeWarp(ServerPlayer player, BellWarp warp) {
		List<BellWarp> warps = new ArrayList<>(getWarps(player));
		warps.removeIf(w -> w.isAt(warp.dimension(), warp.pos()));
		setWarps(player, warps);
	}

	/** Adds the bell to the player's list if it isn't there yet. */
	private static void discover(ServerPlayer player, ServerLevel level, BlockPos pos) {
		Identifier dimension = level.dimension().identifier();
		if (find(player, dimension, pos) != null) return;

		List<BellWarp> warps = new ArrayList<>(getWarps(player));

		if (warps.size() >= config.maxWarps) {
			player.sendSystemMessage(Component.translatable("bellwarps.full", config.maxWarps).withStyle(ChatFormatting.RED));
			return;
		}

		BellWarp warp = new BellWarp(dimension, pos.immutable(), BellWarp.defaultName(pos));
		warps.add(warp);
		setWarps(player, warps);

		player.sendSystemMessage(Component.translatable("bellwarps.discovered", warp.name()).withStyle(ChatFormatting.GOLD));

		if (warps.size() == 1) {
			player.sendSystemMessage(Component.translatable("bellwarps.discovered.hint").withStyle(ChatFormatting.GRAY));
		}
	}

	// ---- Menu ----

	/**
	 * Opens the warp menu on the player's client.
	 *
	 * @param here the bell the player is standing at, or null
	 */
	public static void openMenu(ServerPlayer player, Identifier dimension, BlockPos here) {
		if (!ServerPlayNetworking.canSend(player, BellWarpsPayloads.WarpList.TYPE)) {
			player.sendOverlayMessage(Component.translatable("bellwarps.client_missing").withStyle(ChatFormatting.RED));
			return;
		}

		ServerPlayNetworking.send(player, buildList(player, dimension, here, true));
	}

	/** Sends the updated list to a menu that is already open. */
	public static void refreshMenu(ServerPlayer player) {
		if (!ServerPlayNetworking.canSend(player, BellWarpsPayloads.WarpList.TYPE)) return;

		BlockPos nearby = WarpTeleporter.findNearbyOwnBell(player);
		ServerPlayNetworking.send(player, buildList(player, player.level().dimension().identifier(), nearby, false));
	}

	private static BellWarpsPayloads.WarpList buildList(ServerPlayer player, Identifier dimension, BlockPos here, boolean open) {
		List<BellWarp> warps = getWarps(player);
		int current = -1;

		if (here != null) {
			for (int i = 0; i < warps.size(); i++) {
				if (warps.get(i).isAt(dimension, here)) {
					current = i;
					break;
				}
			}
		}

		return new BellWarpsPayloads.WarpList(warps, current, open);
	}
}
