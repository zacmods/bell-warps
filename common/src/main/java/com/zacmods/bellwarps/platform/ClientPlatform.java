package com.zacmods.bellwarps.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The client-side things that each mod loader does its own way.
 */
public interface ClientPlatform {
	/** True if the server has Bell Warps installed and accepts this packet. */
	boolean canSendToServer(CustomPacketPayload.Type<?> type);

	void sendToServer(CustomPacketPayload payload);
}
