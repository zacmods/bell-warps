package com.zacmods.bellwarps.client;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLScancode;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import com.zacmods.bellwarps.BellWarps;
import com.zacmods.bellwarps.network.BellWarpsPayloads;

public class BellWarpsClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(BellWarps.id("bellwarps"));

	public static final KeyMapping OPEN_MENU = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.bellwarps.open_menu",
			InputConstants.Type.KEYBOARD,
			SDLScancode.SDL_SCANCODE_B,
			CATEGORY
	));

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(BellWarpsPayloads.WarpList.TYPE, (payload, context) -> {
			Minecraft client = context.client();

			if (payload.openScreen()) {
				client.gui.setScreen(new BellWarpScreen(payload.warps(), payload.currentIndex()));
			} else if (client.gui.screen() instanceof BellWarpScreen screen) {
				screen.updateWarps(payload.warps(), payload.currentIndex());
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (OPEN_MENU.consumeClick()) {
				if (client.player != null && ClientPlayNetworking.canSend(BellWarpsPayloads.OpenMenu.TYPE)) {
					ClientPlayNetworking.send(BellWarpsPayloads.OpenMenu.INSTANCE);
				}
			}
		});

		// On the client, claim sneak + use on a bell so the bell doesn't ring locally and
		// the held item isn't used. Fabric still sends the click to the server, which opens the menu.
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
				return InteractionResult.PASS;
			}

			if (player.isShiftKeyDown()
					&& level.getBlockState(hitResult.getBlockPos()).is(Blocks.BELL)
					&& ClientPlayNetworking.canSend(BellWarpsPayloads.Teleport.TYPE)) {
				return InteractionResult.SUCCESS;
			}

			return InteractionResult.PASS;
		});
	}
}
