package com.zacmods.bellwarps.neoforge;

import java.nio.file.Path;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import com.zacmods.bellwarps.BellWarps;
import com.zacmods.bellwarps.network.BellWarpsPayloads;
import com.zacmods.bellwarps.platform.Platform;
import com.zacmods.bellwarps.platform.Services;

@Mod(BellWarps.MOD_ID)
public final class BellWarpsNeoForge implements Platform {
	public BellWarpsNeoForge(IEventBus modBus) {
		Services.platform = this;
		BellWarps.init();

		modBus.addListener(BellWarpsNeoForge::registerPayloads);
		NeoForge.EVENT_BUS.addListener(BellWarpsNeoForge::onRightClickBlock);
	}

	private static void registerPayloads(RegisterPayloadHandlersEvent event) {
		// optional(): players without the mod can still join; the menu just won't open for them.
		// Handlers run on the main game thread (NeoForge's default).
		PayloadRegistrar registrar = event.registrar("1").optional();

		registrar.playToClient(BellWarpsPayloads.WarpList.TYPE, BellWarpsPayloads.WarpList.CODEC,
				(payload, context) -> Services.warpListHandler.accept(payload));

		registrar.playToServer(BellWarpsPayloads.OpenMenu.TYPE, BellWarpsPayloads.OpenMenu.CODEC,
				(payload, context) -> {
					if (context.player() instanceof ServerPlayer player) BellWarps.handleOpenMenu(player);
				});
		registrar.playToServer(BellWarpsPayloads.Teleport.TYPE, BellWarpsPayloads.Teleport.CODEC,
				(payload, context) -> {
					if (context.player() instanceof ServerPlayer player) BellWarps.handleTeleport(player, payload);
				});
		registrar.playToServer(BellWarpsPayloads.Rename.TYPE, BellWarpsPayloads.Rename.CODEC,
				(payload, context) -> {
					if (context.player() instanceof ServerPlayer player) BellWarps.handleRename(player, payload);
				});
		registrar.playToServer(BellWarpsPayloads.Remove.TYPE, BellWarpsPayloads.Remove.CODEC,
				(payload, context) -> {
					if (context.player() instanceof ServerPlayer player) BellWarps.handleRemove(player, payload);
				});
	}

	private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if (BellWarps.onUseBlock(event.getEntity(), event.getLevel(), event.getHand(), event.getPos())) {
			event.setCancellationResult(InteractionResult.SUCCESS);
			event.setCanceled(true);
		}
	}

	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public boolean canSendToPlayer(ServerPlayer player, CustomPacketPayload.Type<?> type) {
		return player.connection.hasChannel(type);
	}

	@Override
	public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
		PacketDistributor.sendToPlayer(player, payload);
	}
}
