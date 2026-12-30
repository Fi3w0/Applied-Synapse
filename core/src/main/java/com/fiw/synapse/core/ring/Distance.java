package com.fiw.synapse.core.ring;

/** Distances as the ring's screen shows them: short enough for a narrow column. */
public final class Distance {
	private static final int KILOMETRES_FROM = 10_000;

	/** Whole blocks as metres, or whole kilometres where the metres would take too many digits. */
	public static String text(double blocks) {
		long metres = Math.round(blocks);
		return metres < KILOMETRES_FROM ? metres + " m" : Math.round(blocks / 1000) + " km";
	}

	private Distance() {
	}
}
