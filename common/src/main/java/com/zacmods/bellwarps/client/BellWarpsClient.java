package com.zacmods.bellwarps.client;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLScancode;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import com.zacmods.bellwarps.BellWarps;
import com.zacmods.bellwarps.network.BellWarpsPayloads;
import com.zacmods.bellwarps.platform.Services;

/**
 * The mod's shared client logic. Each loader's client entry point sets {@link Services#client},
 * registers {@link #openMenuKey} and forwards ticks, clicks and the warp list packet here.
 */
public final class BellWarpsClient {
	public static final String KEY_NAME = "key.bellwarps.open_menu";
	public static final int DEFAULT_KEY = SDLScancode.SDL_SCANCODE_B;

	/** Set by the loader when it registers the key. */
	public static KeyMapping openMenuKey;

	private BellWarpsClient() {
	}

	public static KeyMapping createKey(KeyMapping.Category category) {
		openMenuKey = new KeyMapping(KEY_NAME, InputConstants.Type.KEYBOARD, DEFAULT_KEY, category);
		return openMenuKey;
	}

	/** The id of the "Bell Warps" section in the Controls screen. */
	public static net.minecraft.resources.Identifier categoryId() {
		return BellWarps.id("bellwarps");
	}

	/** Call at the end of every client tick. */
	public static void onClientTick(Minecraft client) {
		if (openMenuKey == null) return;

		while (openMenuKey.consumeClick()) {
			if (client.player != null && Services.client.canSendToServer(BellWarpsPayloads.OpenMenu.TYPE)) {
				Services.client.sendToServer(BellWarpsPayloads.OpenMenu.INSTANCE);
			}
		}
	}

	/** Call on the client thread when the server sends the warp list. */
	public static void handleWarpList(BellWarpsPayloads.WarpList payload) {
		Minecraft client = Minecraft.getInstance();

		if (payload.openScreen()) {
			client.gui.setScreen(new BellWarpScreen(payload.warps(), payload.currentIndex()));
		} else if (client.gui.screen() instanceof BellWarpScreen screen) {
			screen.updateWarps(payload.warps(), payload.currentIndex());
		}
	}

	/**
	 * A player used a block, on the client. Sneak + use on a bell is claimed here so the bell doesn't
	 * ring locally and the held item isn't used; the click still reaches the server, which opens the menu.
	 *
	 * @return true to claim the click
	 */
	public static boolean onUseBlock(Player player, Level level, InteractionHand hand, BlockPos pos) {
		if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return false;

		return player.isShiftKeyDown()
				&& level.getBlockState(pos).is(Blocks.BELL)
				&& Services.client.canSendToServer(BellWarpsPayloads.Teleport.TYPE);
	}
}
