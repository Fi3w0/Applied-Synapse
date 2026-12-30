package com.fiw.synapse.farming;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;

/**
 * Logs in a plane's area that turned out not to be a tree, such as a log cabin, so it is not
 * walked through again at every look.
 */
final class RejectedLogs {
	private static final int TICKS = 200;

	/** The game tick when each is worth another look. */
	private final Map<BlockPos, Long> until = new HashMap<>();

	boolean contains(BlockPos pos, long now) {
		Long end = until.get(pos);
		if (end != null && now >= end) {
			until.remove(pos);
			return false;
		}
		return end != null;
	}

	/** Keeps only those the plane looks at itself: a tall building has many more, and forgetting one walks it all again. */
	void add(Set<BlockPos> logs, BlockPos front, int radius, long now) {
		for (BlockPos log : logs) {
			if (log.getY() == front.getY() && Math.abs(log.getX() - front.getX()) <= 2 * radius
					&& Math.abs(log.getZ() - front.getZ()) <= 2 * radius) {
				until.put(log, now + TICKS);
			}
		}
	}

	/** Something else stands there now. */
	void forget(BlockPos pos) {
		if (!until.isEmpty()) {
			until.remove(pos);
		}
	}

	void clear() {
		until.clear();
	}
}
