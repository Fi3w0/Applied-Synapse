package com.fiw.synapse.core;

/** Short item counts that fit in a slot: 999, 1k, 250k, 3M, 2G. Always rounded down. */
public final class CountFormat {
	private static final String UNITS = "kMGTPE";

	private CountFormat() {
	}

	public static String compact(long count) {
		if (count < 1000) {
			return Long.toString(count);
		}
		long value = count;
		int unit = -1;
		while (value >= 1000) {
			value /= 1000;
			unit++;
		}
		return value + UNITS.substring(unit, unit + 1);
	}
}
