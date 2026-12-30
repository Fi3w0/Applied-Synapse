package com.fiw.synapse.farming;

import java.util.HashSet;

import com.fiw.synapse.core.HarvestArea;
import com.fiw.synapse.core.HarvestSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

/** Whether a plant stands where one Harvesting Plane works, grown or not, for the ring's crosshair. */
final class PlaneReach {
	/** Ring wearers ask four times a second, and an answer about a log takes a walk through its whole tree. */
	private static final int TREE_TICKS = 20;

	private BlockPos treeAt;
	private BlockState treeLog;
	private long treeAsked;
	private boolean treeFelled;

	/** A quick look at the distance alone, one block wider than the area since it starts in front of the plane. */
	static boolean mayReach(BlockPos plane, BlockPos pos, int radius) {
		int reach = 2 * radius + 2;
		return Math.abs(pos.getX() - plane.getX()) <= reach && Math.abs(pos.getZ() - plane.getZ()) <= reach;
	}

	/** @param front the block right in front of the plane */
	boolean tends(ServerLevel level, BlockPos pos, BlockPos front, Direction side,
			HarvestSettings settings, int rangeCards, boolean fellsTrees, boolean harvestsCrops) {
		int radius = settings.radius(rangeCards);
		int reach = 2 * radius + 1;
		if (pos.getY() < front.getY() || Math.abs(pos.getX() - front.getX()) > reach
				|| Math.abs(pos.getZ() - front.getZ()) > reach
				|| !HarvestArea.offsets(side.getStepX(), side.getStepZ(), radius)
						.contains(new HarvestArea.Offset(pos.getX() - front.getX(), pos.getZ() - front.getZ()))) {
			return false;
		}
		// The plane finds a tall plant by its block in the area, so the same plant must reach down to it.
		BlockState state = level.getBlockState(pos);
		BlockPos low = pos;
		while (low.getY() > front.getY()) {
			low = low.below();
			BlockState below = level.getBlockState(low);
			if (!below.is(state.getBlock()) && !below.is(FarmingContent.BEARS_ABOVE)) {
				return false;
			}
		}
		if (state.is(BlockTags.LOGS)) {
			return fellsTrees && TreeScanner.isTreeLog(state) && fells(level, low, state, settings);
		}
		return harvestsCrops && (CropRules.isCrop(state) || CropRules.find(level, low, level.getBlockState(low)) != null);
	}

	private boolean fells(ServerLevel level, BlockPos log, BlockState state, HarvestSettings settings) {
		long now = level.getGameTime();
		if (!log.equals(treeAt) || state != treeLog || now < treeAsked || now - treeAsked >= TREE_TICKS) {
			treeAt = log.immutable();
			treeLog = state;
			treeAsked = now;
			treeFelled = !TreeScanner.scan(level, log, settings, new HashSet<>()).isEmpty();
		}
		return treeFelled;
	}
}
