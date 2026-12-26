package com.zacmods.bellwarps;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

public final class WarpTeleporter {
	/** How close (in blocks) a player must be to a bell to count as "at" it. */
	private static final int NEARBY_RADIUS = 6;

	/** Vertical offsets to try, in order. Village bells sit on a pedestal, so one below comes first. */
	private static final int[] DY_ORDER = {-1, 0, -2, 1, 2};

	private static final Map<UUID, Long> LAST_WARP = new ConcurrentHashMap<>();

	private WarpTeleporter() {
	}

	public static void teleport(ServerPlayer player, BellWarp warp) {
		if (!player.isAlive() || player.isRemoved()) return;

		BellWarpsConfig config = BellWarps.config;
		Identifier currentDimension = player.level().dimension().identifier();

		if (!config.allowCrossDimension && !warp.dimension().equals(currentDimension)) {
			player.sendOverlayMessage(Component.translatable("bellwarps.cross_dimension_disabled").withStyle(ChatFormatting.RED));
			return;
		}

		if (!config.allowRemoteMenu && findNearbyOwnBell(player) == null) {
			player.sendOverlayMessage(Component.translatable("bellwarps.need_bell").withStyle(ChatFormatting.RED));
			return;
		}

		long now = System.currentTimeMillis();
		Long last = LAST_WARP.get(player.getUUID());

		if (last != null && config.cooldownSeconds > 0) {
			long remainingMs = config.cooldownSeconds * 1000L - (now - last);

			if (remainingMs > 0) {
				long seconds = (remainingMs + 999) / 1000;
				player.sendOverlayMessage(Component.translatable("bellwarps.cooldown", seconds).withStyle(ChatFormatting.YELLOW));
				return;
			}
		}

		ServerLevel target = player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, warp.dimension()));

		if (target == null) {
			player.sendOverlayMessage(Component.translatable("bellwarps.unknown_dimension").withStyle(ChatFormatting.RED));
			return;
		}

		BlockPos bell = warp.pos();

		if (!target.getBlockState(bell).is(Blocks.BELL)) {
			BellWarps.removeWarp(player, warp);
			player.sendSystemMessage(Component.translatable("bellwarps.bell_gone", warp.name()).withStyle(ChatFormatting.RED));
			BellWarps.refreshMenu(player);
			return;
		}

		BlockPos spot = findSafeSpot(target, bell);

		if (spot == null) {
			player.sendOverlayMessage(Component.translatable("bellwarps.no_safe_spot", warp.name()).withStyle(ChatFormatting.RED));
			return;
		}

		Vec3 destination = new Vec3(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);

		// Face the bell on arrival.
		double dx = (bell.getX() + 0.5) - destination.x;
		double dz = (bell.getZ() + 0.5) - destination.z;
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

		Level origin = player.level();
		origin.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);

		if (player.isPassenger()) {
			player.stopRiding();
		}

		player.teleport(new TeleportTransition(target, destination, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
		player.resetFallDistance();

		target.playSound(null, spot, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
		player.sendOverlayMessage(Component.translatable("bellwarps.teleported", warp.name()).withStyle(ChatFormatting.GOLD));

		LAST_WARP.put(player.getUUID(), now);
	}

	/**
	 * Looks for a spot next to the bell with solid ground and two blocks of open space,
	 * trying the closest positions first. Returns null if there is none.
	 */
	public static BlockPos findSafeSpot(ServerLevel level, BlockPos bell) {
		for (int radius = 1; radius <= 3; radius++) {
			for (int dy : DY_ORDER) {
				for (int dx = -radius; dx <= radius; dx++) {
					for (int dz = -radius; dz <= radius; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;

						BlockPos candidate = bell.offset(dx, dy, dz);
						if (isSafe(level, candidate)) return candidate;
					}
				}
			}
		}

		// Last resort: on top of the bell's frame.
		BlockPos above = bell.above();
		return isSafe(level, above) ? above : null;
	}

	private static boolean isSafe(ServerLevel level, BlockPos feet) {
		BlockPos floor = feet.below();
		BlockState floorState = level.getBlockState(floor);

		if (!floorState.isFaceSturdy(level, floor, Direction.UP)) return false;
		if (floorState.is(Blocks.MAGMA_BLOCK) || floorState.is(Blocks.CAMPFIRE) || floorState.is(Blocks.SOUL_CAMPFIRE)) return false;

		return isOpen(level, feet) && isOpen(level, feet.above());
	}

	private static boolean isOpen(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.SWEET_BERRY_BUSH)
				|| state.is(Blocks.POWDER_SNOW) || state.is(Blocks.COBWEB)) {
			return false;
		}

		return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
	}

	/** The position of one of the player's own bells within a few blocks of them, or null. */
	public static BlockPos findNearbyOwnBell(ServerPlayer player) {
		Level level = player.level();
		Identifier dimension = level.dimension().identifier();
		BlockPos playerPos = player.blockPosition();
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;

		for (BellWarp warp : BellWarps.getWarps(player)) {
			if (!warp.dimension().equals(dimension)) continue;

			double distance = warp.pos().distSqr(playerPos);

			if (distance <= NEARBY_RADIUS * NEARBY_RADIUS && distance < bestDistance && level.getBlockState(warp.pos()).is(Blocks.BELL)) {
				best = warp.pos();
				bestDistance = distance;
			}
		}

		return best;
	}
}
