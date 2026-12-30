package com.fiw.synapse.core;

/**
 * Count maths of the refill, maximum and craft settings. {@code blocks} is the number of
 * compressed items on the network and {@code ratio} the loose items in one of them; an item
 * without a compressed form has 0 blocks.
 */
public final class StockLimits {
	private StockLimits() {
	}

	/** Loose plus compressed, counted in loose items. Stops at the largest long. */
	public static long total(long loose, long blocks, int ratio) {
		if (blocks > (Long.MAX_VALUE - loose) / ratio) {
			return Long.MAX_VALUE;
		}
		return loose + blocks * ratio;
	}

	/** Compressed items to unpack so that loose reaches the target again. */
	public static long refillCrafts(long loose, long target, long blocks, int ratio) {
		if (loose >= target) {
			return 0;
		}
		// Rounded up without adding first, which would wrap for a huge target.
		return Math.min(blocks, (target - loose - 1) / ratio + 1);
	}

	/** How much is missing from the target when loose and compressed items together fall short. */
	public static long shortfall(long loose, long blocks, int ratio, long target) {
		return Math.max(0, target - total(loose, blocks, ratio));
	}

	/**
	 * What to remove because of a maximum. Loose items above {@code floor} go first, then whole
	 * compressed items. A maximum below the floor acts as the floor, so it never empties the
	 * stock the rule is meant to keep.
	 *
	 * @param max   the maximum, 0 for none
	 * @param floor loose items the rule keeps (target plus margin)
	 */
	public static Excess excess(long loose, long blocks, int ratio, long max, long floor) {
		if (max <= 0) {
			return Excess.NONE;
		}
		long over = total(loose, blocks, ratio) - Math.max(max, floor);
		if (over <= 0) {
			return Excess.NONE;
		}
		long fromLoose = Math.min(over, Math.max(0, loose - floor));
		long fromBlocks = Math.min(blocks, (over - fromLoose) / ratio);
		return new Excess(fromLoose, fromBlocks);
	}

	/** Loose and compressed items above the maximum. */
	public record Excess(long loose, long blocks) {
		static final Excess NONE = new Excess(0, 0);
	}
}
