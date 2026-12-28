package com.zacmods.bellwarps.platform;

import java.util.function.Consumer;

import com.zacmods.bellwarps.network.BellWarpsPayloads;

/**
 * Holds the loader's {@link Platform} and {@link ClientPlatform}. The loader's entry point sets these first.
 */
public final class Services {
	public static Platform platform;
	public static ClientPlatform client;

	/**
	 * What to do when the warp list arrives on the client. Set by the client entry point, so the
	 * loaders' server-side packet registration never has to touch client-only code.
	 */
	public static Consumer<BellWarpsPayloads.WarpList> warpListHandler = payload -> {
	};

	private Services() {
	}
}
