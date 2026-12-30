package com.fiw.synapse.core;

/**
 * Redstone strength of the Analog Level Emitter. 0 at or below the lower bound, 15 at or
 * above the upper bound, 1 to 14 in even steps in between. When the upper bound is not above
 * the lower bound it acts like a plain level emitter: 15 at or above the upper bound, else 0.
 */
public final class AnalogSignal {
	public static final int MAX = 15;
	public static final long DEFAULT_LOWER = 0;
	public static final long DEFAULT_UPPER = 1000;

	private AnalogSignal() {
	}

	public static int strength(long stock, long lower, long upper) {
		stock = Math.max(0, stock);
		lower = Math.max(0, lower);
		upper = Math.max(0, upper);
		if (stock >= upper) {
			return MAX;
		}
		if (upper <= lower || stock <= lower) {
			return 0;
		}
		// stock - lower and upper - lower are positive and cannot overflow: 0 <= lower < stock < upper.
		double fraction = (double) (stock - lower) / (double) (upper - lower);
		return Math.min(MAX - 1, 1 + (int) Math.floor(fraction * (MAX - 1)));
	}
}
