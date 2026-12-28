package com.zacmods.bellwarps.neoforge;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionResult;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import com.zacmods.bellwarps.BellWarps;
import com.zacmods.bellwarps.client.BellWarpsClient;
import com.zacmods.bellwarps.platform.ClientPlatform;
import com.zacmods.bellwarps.platform.Services;

/** Client-only half of the NeoForge entry point. NeoForge only loads this on the client. */
@Mod(value = BellWarps.MOD_ID, dist = Dist.CLIENT)
public final class BellWarpsNeoForgeClient implements ClientPlatform {
	public BellWarpsNeoForgeClient(IEventBus modBus) {
		Services.client = this;
		Services.warpListHandler = BellWarpsClient::handleWarpList;

		modBus.addListener(BellWarpsNeoForgeClient::registerKeys);
		NeoForge.EVENT_BUS.addListener(BellWarpsNeoForgeClient::onClientTick);
		NeoForge.EVENT_BUS.addListener(BellWarpsNeoForgeClient::onRightClickBlock);
	}

	private static void registerKeys(RegisterKeyMappingsEvent event) {
		KeyMapping.Category category = new KeyMapping.Category(BellWarpsClient.categoryId());
		event.registerCategory(category);
		event.register(BellWarpsClient.createKey(category));
	}

	private static void onClientTick(ClientTickEvent.Post event) {
		BellWarpsClient.onClientTick(Minecraft.getInstance());
	}

	private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if (BellWarpsClient.onUseBlock(event.getEntity(), event.getLevel(), event.getHand(), event.getPos())) {
			event.setCancellationResult(InteractionResult.SUCCESS);
			event.setCanceled(true);
		}
	}

	@Override
	public boolean canSendToServer(CustomPacketPayload.Type<?> type) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		return connection != null && connection.hasChannel(type);
	}

	@Override
	public void sendToServer(CustomPacketPayload payload) {
		ClientPacketDistributor.sendToServer(payload);
	}
}
