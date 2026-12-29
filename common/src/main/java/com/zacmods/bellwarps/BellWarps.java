package com.zacmods.bellwarps;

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
import net.minecraft.world.level.block.Blocks;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import com.zacmods.bellwarps.network.BellWarpsPayloads;
import com.zacmods.bellwarps.platform.Services;

/**
 * The mod's shared server logic. Each loader's entry point calls {@link #init()} and forwards
 * bell clicks and packets here.
 */
public final class BellWarps {
	public static final String MOD_ID = "bellwarps";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static BellWarpsConfig config = new BellWarpsConfig();

	private BellWarps() {
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	/** Call once from the loader's entry point, after setting {@link Services#platform}. */
	public static void init() {
		config = BellWarpsConfig.load();
		LOGGER.info("Bell Warps loaded");
	}

	// ---- Events (forwarded by each loader) ----

	/**
	 * A player used (right-clicked) a block, on the server.
	 *
	 * @return true if the click was handled (sneak + use on a bell opens the menu), so the loader should
	 *         stop the bell from ringing; false to let the game carry on as normal
	 */
	public static boolean onUseBlock(Player player, Level level, InteractionHand hand, BlockPos pos) {
		if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return false;
		if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) return false;
		if (!level.getBlockState(pos).is(Blocks.BELL) || !level.mayInteract(player, pos)) return false;

		discover(serverPlayer, serverLevel, pos);

		if (player.isShiftKeyDown()) {
			// Sneak + use: open the menu instead of ringing.
			openMenu(serverPlayer, serverLevel.dimension().identifier(), pos);
			return true;
		}

		// Plain use: let the bell ring as normal.
		return false;
	}

	// ---- Packets from the client (forwarded by each loader, on the server thread) ----

	public static void handleOpenMenu(ServerPlayer player) {
		BlockPos nearby = WarpTeleporter.findNearbyOwnBell(player);

		if (!config.allowRemoteMenu && nearby == null) {
			player.sendOverlayMessage(Component.translatable("bellwarps.need_bell").withStyle(ChatFormatting.RED));
			return;
		}

		openMenu(player, player.level().dimension().identifier(), nearby);
	}

	public static void handleTeleport(ServerPlayer player, BellWarpsPayloads.Teleport payload) {
		BellWarp warp = find(player, payload.dimension(), payload.pos());
		if (warp != null) WarpTeleporter.teleport(player, warp);
	}

	public static void handleRename(ServerPlayer player, BellWarpsPayloads.Rename payload) {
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
	}

	public static void handleRemove(ServerPlayer player, BellWarpsPayloads.Remove payload) {
		BellWarp warp = find(player, payload.dimension(), payload.pos());

		if (warp != null) {
			removeWarp(player, warp);
			player.sendOverlayMessage(Component.translatable("bellwarps.removed", warp.name()).withStyle(ChatFormatting.GRAY));
		}

		refreshMenu(player);
	}

	// ---- Warp list helpers ----

	/** Bells a player has rung. Stored per world in BellWarpsData and kept when they die. */
	public static List<BellWarp> getWarps(ServerPlayer player) {
		return BellWarpsData.get(player.level().getServer()).getWarps(player.getUUID());
	}

	public static void setWarps(ServerPlayer player, List<BellWarp> warps) {
		BellWarpsData.get(player.level().getServer()).setWarps(player.getUUID(), warps);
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
		if (!Services.platform.canSendToPlayer(player, BellWarpsPayloads.WarpList.TYPE)) {
			player.sendOverlayMessage(Component.translatable("bellwarps.client_missing").withStyle(ChatFormatting.RED));
			return;
		}

		Services.platform.sendToPlayer(player, buildList(player, dimension, here, true));
	}

	/** Sends the updated list to a menu that is already open. */
	public static void refreshMenu(ServerPlayer player) {
		if (!Services.platform.canSendToPlayer(player, BellWarpsPayloads.WarpList.TYPE)) return;

		BlockPos nearby = WarpTeleporter.findNearbyOwnBell(player);
		Services.platform.sendToPlayer(player, buildList(player, player.level().dimension().identifier(), nearby, false));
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
