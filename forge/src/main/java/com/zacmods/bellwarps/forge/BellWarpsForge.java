package com.zacmods.bellwarps.forge;

import java.nio.file.Path;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;

import com.zacmods.bellwarps.BellWarps;
import com.zacmods.bellwarps.network.BellWarpsPayloads;
import com.zacmods.bellwarps.platform.Platform;
import com.zacmods.bellwarps.platform.Services;

@Mod(BellWarps.MOD_ID)
public final class BellWarpsForge implements Platform {
	/** One channel carries all of the mod's packets. Handlers run on the main game thread (addMain). */
	public static final Channel<CustomPacketPayload> CHANNEL = ChannelBuilder.named(BellWarps.id("main"))
			.networkProtocolVersion(1)
			// optional(): players without the mod can still join; the menu just won't open for them.
			.optional()
			.payloadChannel()
			.play()
				.clientbound()
					.addMain(BellWarpsPayloads.WarpList.TYPE, codec(BellWarpsPayloads.WarpList.CODEC),
							(payload, context) -> Services.warpListHandler.accept(payload))
				.serverbound()
					.addMain(BellWarpsPayloads.OpenMenu.TYPE, codec(BellWarpsPayloads.OpenMenu.CODEC),
							(payload, context) -> {
								if (context.getSender() != null) BellWarps.handleOpenMenu(context.getSender());
							})
					.addMain(BellWarpsPayloads.Teleport.TYPE, codec(BellWarpsPayloads.Teleport.CODEC),
							(payload, context) -> {
								if (context.getSender() != null) BellWarps.handleTeleport(context.getSender(), payload);
							})
					.addMain(BellWarpsPayloads.Rename.TYPE, codec(BellWarpsPayloads.Rename.CODEC),
							(payload, context) -> {
								if (context.getSender() != null) BellWarps.handleRename(context.getSender(), payload);
							})
					.addMain(BellWarpsPayloads.Remove.TYPE, codec(BellWarpsPayloads.Remove.CODEC),
							(payload, context) -> {
								if (context.getSender() != null) BellWarps.handleRemove(context.getSender(), payload);
							})
			.build();

	public BellWarpsForge(FMLJavaModLoadingContext context) {
		Services.platform = this;
		BellWarps.init();

		PlayerInteractEvent.RightClickBlock.BUS.addListener(BellWarpsForge::onRightClickBlock);

		if (FMLEnvironment.dist == Dist.CLIENT) {
			BellWarpsForgeClient.init();
		}
	}

	/** Returning true cancels the event (Forge's event bus 7 style). */
	private static boolean onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if (BellWarps.onUseBlock(event.getEntity(), event.getLevel(), event.getHand(), event.getPos())) {
			event.setCancellationResult(InteractionResult.SUCCESS);
			return true;
		}

		return false;
	}

	/** The packets' codecs work on any buffer; Forge's builder wants the exact buffer type it uses. */
	@SuppressWarnings("unchecked")
	private static <T> StreamCodec<RegistryFriendlyByteBuf, T> codec(StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		return (StreamCodec<RegistryFriendlyByteBuf, T>) codec;
	}

	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public boolean canSendToPlayer(ServerPlayer player, CustomPacketPayload.Type<?> type) {
		return CHANNEL.isRemotePresent(player.connection.getConnection());
	}

	@Override
	public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
		CHANNEL.send(payload, PacketDistributor.PLAYER.with(player));
	}
}
