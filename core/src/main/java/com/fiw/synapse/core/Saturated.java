package com.fiw.synapse.core;

/** Sums and products of counts that are not negative: they stop at the largest long instead of wrapping around. */
public final class Saturated {
	private Saturated() {
	}

	public static long add(long a, long b) {
		return wrapped(a + b);
	}

	/** An amount AE2 added up without a stop: past the largest long the sum wraps below zero. */
	public static long wrapped(long sum) {
		return sum < 0 ? Long.MAX_VALUE : sum;
	}

	public static long times(long a, long b) {
		return a != 0 && b > Long.MAX_VALUE / a ? Long.MAX_VALUE : a * b;
	}
}
