package com.zacmods.bellwarps.forge;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionResult;

import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.network.PacketDistributor;

import com.zacmods.bellwarps.client.BellWarpsClient;
import com.zacmods.bellwarps.platform.ClientPlatform;
import com.zacmods.bellwarps.platform.Services;

/** Client-only half of the Forge entry point. Only called when running on a client. */
public final class BellWarpsForgeClient implements ClientPlatform {
	private BellWarpsForgeClient() {
	}

	static void init() {
		Services.client = new BellWarpsForgeClient();
		Services.warpListHandler = BellWarpsClient::handleWarpList;

		RegisterKeyMappingsEvent.BUS.addListener(event ->
				event.register(BellWarpsClient.createKey(KeyMapping.Category.register(BellWarpsClient.categoryId()))));
		TickEvent.ClientTickEvent.Post.BUS.addListener(event -> BellWarpsClient.onClientTick(Minecraft.getInstance()));
		PlayerInteractEvent.RightClickBlock.BUS.addListener(BellWarpsForgeClient::onRightClickBlock);
	}

	/** Returning true cancels the event (Forge's event bus 7 style). */
	private static boolean onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if (BellWarpsClient.onUseBlock(event.getEntity(), event.getLevel(), event.getHand(), event.getPos())) {
			event.setCancellationResult(InteractionResult.SUCCESS);
			return true;
		}

		return false;
	}

	@Override
	public boolean canSendToServer(CustomPacketPayload.Type<?> type) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		return connection != null && BellWarpsForge.CHANNEL.isRemotePresent(connection.getConnection());
	}

	@Override
	public void sendToServer(CustomPacketPayload payload) {
		BellWarpsForge.CHANNEL.send(payload, PacketDistributor.SERVER.noArg());
	}
}
