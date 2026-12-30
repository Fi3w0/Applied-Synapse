package com.fiw.synapse.core;

/**
 * Count maths of one Stock Keeper rule: an item X kept loose at a target Y, with a
 * compressed form Z made from {@code ratio} of X (for example 9 iron ingots to 1 iron block).
 *
 * <p>The margin is loose X kept on top of the target and never compressed. It leaves room
 * for what the network uses between two checks, so loose X does not fall under the target
 * right after a compression. Its size is not decided yet (DOCUMENTATION.md, Settings).
 *
 * <p>This is the first, simple piece of the planned maths. Cap handling and the refill
 * toggle come with the Stock Keeper itself.
 */
public final class StockKeeperMath {
	private StockKeeperMath() {
	}

	/**
	 * How many Z to craft now. Only the surplus of X above {@code target + margin} is
	 * compressed, and only whole Z: a partial batch stays loose. Once they are crafted,
	 * loose X is at least {@code target + margin} and less than {@code target + margin + ratio}.
	 *
	 * @param loose  loose X on the network, not negative
	 * @param target loose X the player wants kept (Y), not negative
	 * @param margin loose X kept on top of the target, not negative
	 * @param ratio  X needed for one Z, at least 1
	 * @return Z to craft, 0 when there is nothing to compress
	 */
	public static long compressCount(long loose, long target, long margin, int ratio) {
		if (ratio < 1) {
			throw new IllegalArgumentException("ratio must be at least 1: " + ratio);
		}
		if (loose < 0 || target < 0 || margin < 0) {
			throw new IllegalArgumentException("loose, target and margin must not be negative");
		}
		// AE2 counts are longs: a huge target plus margin must not wrap around.
		long floor = target > Long.MAX_VALUE - margin ? Long.MAX_VALUE : target + margin;
		return loose <= floor ? 0 : (loose - floor) / ratio;
	}
}
