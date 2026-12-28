package com.zacmods.bellwarps;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * One remembered bell: which dimension it is in, where it is, and what the player called it.
 */
public record BellWarp(Identifier dimension, BlockPos pos, String name) {
	public static final int MAX_NAME_LENGTH = 32;

	public static final Codec<BellWarp> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Identifier.CODEC.fieldOf("dimension").forGetter(BellWarp::dimension),
			BlockPos.CODEC.fieldOf("pos").forGetter(BellWarp::pos),
			Codec.STRING.fieldOf("name").forGetter(BellWarp::name)
	).apply(instance, BellWarp::new));

	public static final StreamCodec<ByteBuf, BellWarp> STREAM_CODEC = StreamCodec.composite(
			Identifier.STREAM_CODEC, BellWarp::dimension,
			BlockPos.STREAM_CODEC, BellWarp::pos,
			ByteBufCodecs.STRING_UTF8, BellWarp::name,
			BellWarp::new
	);

	public boolean isAt(Identifier dimension, BlockPos pos) {
		return this.dimension.equals(dimension) && this.pos.equals(pos);
	}

	public BellWarp withName(String newName) {
		return new BellWarp(this.dimension, this.pos, newName);
	}

	public static String defaultName(BlockPos pos) {
		return "Bell at " + pos.getX() + ", " + pos.getZ();
	}

	/**
	 * Strips formatting codes and control characters and trims to the max length.
	 * Returns an empty string if nothing usable is left.
	 */
	public static String sanitizeName(String raw) {
		if (raw == null) return "";
		StringBuilder out = new StringBuilder();

		for (int i = 0; i < raw.length() && out.length() < MAX_NAME_LENGTH; i++) {
			char c = raw.charAt(i);
			if (c == '\u00A7' || c < 32 || c == 127) continue;
			out.append(c);
		}

		return out.toString().strip();
	}
}
