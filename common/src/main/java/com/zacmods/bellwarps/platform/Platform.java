package com.zacmods.bellwarps.platform;

import java.nio.file.Path;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * The few server-side things that each mod loader (Fabric, NeoForge, Forge) does its own way.
 * Each loader sets one of these in {@link Services} before anything else runs.
 */
public interface Platform {
	/** The game's config folder. */
	Path configDir();

	/** True if this player's game has Bell Warps installed and can receive this packet. */
	boolean canSendToPlayer(ServerPlayer player, CustomPacketPayload.Type<?> type);

	void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);
}
