package com.fiw.synapse.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The flat, one block high area a Harvesting Plane works on. Offsets are relative to the block
 * right in front of the plane.
 */
public final class HarvestArea {
	private static final int CACHED_MAX_RADIUS = 4;
	private static final int[][] DIRS = { { 0, 0 }, { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
	private static final List<Offset>[][] CACHE = buildCache();

	/** One block of the area, east (x) and south (z) of the block in front. */
	public record Offset(int x, int z) {
	}

	/**
	 * A plane facing up or down ({@code forwardX} and {@code forwardZ} both 0) covers a square
	 * centred on the block in front. A plane facing sideways covers a square of the same size
	 * that starts at that block and reaches forward.
	 */
	public static List<Offset> offsets(int forwardX, int forwardZ, int radius) {
		if (radius >= 0 && radius <= CACHED_MAX_RADIUS) {
			int dir = dirIndex(forwardX, forwardZ);
			if (dir >= 0) {
				return CACHE[dir][radius];
			}
		}
		return compute(forwardX, forwardZ, radius);
	}

	@SuppressWarnings("unchecked")
	private static List<Offset>[][] buildCache() {
		List<Offset>[][] table = new List[DIRS.length][CACHED_MAX_RADIUS + 1];
		for (int d = 0; d < DIRS.length; d++) {
			for (int r = 0; r <= CACHED_MAX_RADIUS; r++) {
				table[d][r] = List.copyOf(compute(DIRS[d][0], DIRS[d][1], r));
			}
		}
		return table;
	}

	private static int dirIndex(int forwardX, int forwardZ) {
		if (forwardX == 0 && forwardZ == 0) {
			return 0;
		}
		if (forwardX == 1 && forwardZ == 0) {
			return 1;
		}
		if (forwardX == -1 && forwardZ == 0) {
			return 2;
		}
		if (forwardX == 0 && forwardZ == 1) {
			return 3;
		}
		if (forwardX == 0 && forwardZ == -1) {
			return 4;
		}
		return -1;
	}

	private static List<Offset> compute(int forwardX, int forwardZ, int radius) {
		List<Offset> result = new ArrayList<>();
		int size = 2 * radius + 1;
		if (forwardX == 0 && forwardZ == 0) {
			for (int x = -radius; x <= radius; x++) {
				for (int z = -radius; z <= radius; z++) {
					result.add(new Offset(x, z));
				}
			}
		} else {
			for (int depth = 0; depth < size; depth++) {
				for (int side = -radius; side <= radius; side++) {
					result.add(new Offset(forwardX * depth - forwardZ * side, forwardZ * depth + forwardX * side));
				}
			}
		}
		return result;
	}

	private HarvestArea() {
	}
}
