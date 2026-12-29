package com.zacmods.bellwarps;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Every player's bell list, stored in the world's own data folder (not inside player files),
 * so removing the mod leaves player data untouched. Lists are kept when a player dies.
 */
public final class BellWarpsData extends SavedData {
	private static final Codec<BellWarpsData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, BellWarp.CODEC.listOf())
					.fieldOf("players")
					.forGetter(data -> data.players)
	).apply(instance, BellWarpsData::new));

	private static final SavedDataType<BellWarpsData> TYPE =
			new SavedDataType<>(BellWarps.id("warps"), BellWarpsData::new, CODEC, null);

	private final Map<UUID, List<BellWarp>> players;

	private BellWarpsData() {
		this.players = new HashMap<>();
	}

	private BellWarpsData(Map<UUID, List<BellWarp>> players) {
		this.players = new HashMap<>();
		players.forEach((uuid, warps) -> this.players.put(uuid, List.copyOf(warps)));
	}

	public static BellWarpsData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public List<BellWarp> getWarps(UUID player) {
		return this.players.getOrDefault(player, List.of());
	}

	public void setWarps(UUID player, List<BellWarp> warps) {
		if (warps.isEmpty()) {
			this.players.remove(player);
		} else {
			this.players.put(player, List.copyOf(warps));
		}

		this.setDirty();
	}
}
