package com.zacmods.bellwarps;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Server-side settings, stored in config/bellwarps.json. Created with defaults on first launch.
 */
public final class BellWarpsConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** Seconds a player must wait between warps. 0 disables the cooldown. */
	public int cooldownSeconds = 5;

	/** If true, the menu key works anywhere. If false, players must stand next to one of their bells to warp. */
	public boolean allowRemoteMenu = true;

	/** If false, players can only warp to bells in the dimension they are currently in. */
	public boolean allowCrossDimension = true;

	/** The most bells one player can remember. */
	public int maxWarps = 50;

	public static BellWarpsConfig load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(BellWarps.MOD_ID + ".json");
		BellWarpsConfig config = null;

		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				config = GSON.fromJson(reader, BellWarpsConfig.class);
			} catch (Exception e) {
				BellWarps.LOGGER.error("Could not read {}, using defaults", path, e);
			}
		}

		if (config == null) config = new BellWarpsConfig();

		config.cooldownSeconds = Math.max(0, config.cooldownSeconds);
		config.maxWarps = Math.max(1, config.maxWarps);

		try (Writer writer = Files.newBufferedWriter(path)) {
			GSON.toJson(config, writer);
		} catch (IOException e) {
			BellWarps.LOGGER.warn("Could not write {}", path, e);
		}

		return config;
	}
}
