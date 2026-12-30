package com.fiw.synapse;

/** Java 21's {@code Math.clamp} for Java 17. Minecraft's own has no version for {@code long} and would round. */
public final class Numbers {
	public static int clamp(long value, int min, int max) {
		return (int) Math.min(max, Math.max(value, min));
	}

	public static long clamp(long value, long min, long max) {
		return Math.min(max, Math.max(value, min));
	}

	public static float clamp(float value, float min, float max) {
		return Math.min(max, Math.max(value, min));
	}

	public static double clamp(double value, double min, double max) {
		return Math.min(max, Math.max(value, min));
	}

	private Numbers() {
	}
}
