package com.zacmods.bellwarps.fabric.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionResult;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import com.zacmods.bellwarps.client.BellWarpsClient;
import com.zacmods.bellwarps.network.BellWarpsPayloads;
import com.zacmods.bellwarps.platform.ClientPlatform;
import com.zacmods.bellwarps.platform.Services;

public class BellWarpsFabricClient implements ClientModInitializer, ClientPlatform {
	@Override
	public void onInitializeClient() {
		Services.client = this;

		KeyMappingHelper.registerKeyMapping(BellWarpsClient.createKey(KeyMapping.Category.register(BellWarpsClient.categoryId())));

		ClientPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.WarpList.TYPE,
				(payload, context) -> BellWarpsClient.handleWarpList(payload));

		ClientTickEvents.END_CLIENT_TICK.register(BellWarpsClient::onClientTick);

		UseBlockCallback.EVENT.register((player, level, hand, hitResult) ->
				BellWarpsClient.onUseBlock(player, level, hand, hitResult.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
	}

	@Override
	public boolean canSendToServer(CustomPacketPayload.Type<?> type) {
		return ClientPlayNetworking.canSend(type);
	}

	@Override
	public void sendToServer(CustomPacketPayload payload) {
		ClientPlayNetworking.send(payload);
	}
}
