package com.zacmods.bellwarps.network;

import java.util.List;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import com.zacmods.bellwarps.BellWarp;
import com.zacmods.bellwarps.BellWarps;

/**
 * All packets the mod sends. "Clientbound" goes server to client, "serverbound" goes client to server.
 */
public final class BellWarpsPayloads {
	private BellWarpsPayloads() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(WarpList.TYPE, WarpList.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OpenMenu.TYPE, OpenMenu.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Teleport.TYPE, Teleport.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Rename.TYPE, Rename.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Remove.TYPE, Remove.CODEC);
	}

	/**
	 * The player's bell list. {@code currentIndex} is the bell they are standing at (or -1).
	 * {@code openScreen} is true to open the menu, false to refresh it if it is already open.
	 */
	public record WarpList(List<BellWarp> warps, int currentIndex, boolean openScreen) implements CustomPacketPayload {
		public static final Type<WarpList> TYPE = new Type<>(BellWarps.id("warp_list"));
		public static final StreamCodec<ByteBuf, WarpList> CODEC = StreamCodec.composite(
				BellWarp.STREAM_CODEC.apply(ByteBufCodecs.list()), WarpList::warps,
				ByteBufCodecs.VAR_INT, WarpList::currentIndex,
				ByteBufCodecs.BOOL, WarpList::openScreen,
				WarpList::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Sent when the player presses the menu key. */
	public static final class OpenMenu implements CustomPacketPayload {
		public static final OpenMenu INSTANCE = new OpenMenu();
		public static final Type<OpenMenu> TYPE = new Type<>(BellWarps.id("open_menu"));
		public static final StreamCodec<ByteBuf, OpenMenu> CODEC = StreamCodec.unit(INSTANCE);

		private OpenMenu() {
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record Teleport(Identifier dimension, BlockPos pos) implements CustomPacketPayload {
		public static final Type<Teleport> TYPE = new Type<>(BellWarps.id("teleport"));
		public static final StreamCodec<ByteBuf, Teleport> CODEC = StreamCodec.composite(
				Identifier.STREAM_CODEC, Teleport::dimension,
				BlockPos.STREAM_CODEC, Teleport::pos,
				Teleport::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record Rename(Identifier dimension, BlockPos pos, String name) implements CustomPacketPayload {
		public static final Type<Rename> TYPE = new Type<>(BellWarps.id("rename"));
		public static final StreamCodec<ByteBuf, Rename> CODEC = StreamCodec.composite(
				Identifier.STREAM_CODEC, Rename::dimension,
				BlockPos.STREAM_CODEC, Rename::pos,
				ByteBufCodecs.stringUtf8(BellWarp.MAX_NAME_LENGTH * 4), Rename::name,
				Rename::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record Remove(Identifier dimension, BlockPos pos) implements CustomPacketPayload {
		public static final Type<Remove> TYPE = new Type<>(BellWarps.id("remove"));
		public static final StreamCodec<ByteBuf, Remove> CODEC = StreamCodec.composite(
				Identifier.STREAM_CODEC, Remove::dimension,
				BlockPos.STREAM_CODEC, Remove::pos,
				Remove::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
