package com.zacmods.bellwarps.fabric;

import java.nio.file.Path;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

import com.zacmods.bellwarps.BellWarps;
import com.zacmods.bellwarps.network.BellWarpsPayloads;
import com.zacmods.bellwarps.platform.Platform;
import com.zacmods.bellwarps.platform.Services;

public class BellWarpsFabric implements ModInitializer, Platform {
	@Override
	public void onInitialize() {
		Services.platform = this;
		BellWarps.init();

		PayloadTypeRegistry.clientboundPlay().register(BellWarpsPayloads.WarpList.TYPE, BellWarpsPayloads.WarpList.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BellWarpsPayloads.OpenMenu.TYPE, BellWarpsPayloads.OpenMenu.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BellWarpsPayloads.Teleport.TYPE, BellWarpsPayloads.Teleport.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BellWarpsPayloads.Rename.TYPE, BellWarpsPayloads.Rename.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BellWarpsPayloads.Remove.TYPE, BellWarpsPayloads.Remove.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.OpenMenu.TYPE,
				(payload, context) -> BellWarps.handleOpenMenu(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.Teleport.TYPE,
				(payload, context) -> BellWarps.handleTeleport(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.Rename.TYPE,
				(payload, context) -> BellWarps.handleRename(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.Remove.TYPE,
				(payload, context) -> BellWarps.handleRemove(context.player(), payload));

		UseBlockCallback.EVENT.register((player, level, hand, hitResult) ->
				BellWarps.onUseBlock(player, level, hand, hitResult.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
	}

	@Override
	public Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	@Override
	public boolean canSendToPlayer(ServerPlayer player, CustomPacketPayload.Type<?> type) {
		return ServerPlayNetworking.canSend(player, type);
	}

	@Override
	public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
		ServerPlayNetworking.send(player, payload);
	}
}
