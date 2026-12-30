package com.fiw.synapse.core.integration;

/** Kinds of ME network devices marked on minimaps and map overlays. */
public enum NetworkMarkerKind {
	DRIVE(0xFF9BCFFF, 1),
	CRAFTING_CPU(0xFF6CE1C4, 2),
	SECURITY_STATION(0xFFE8B238, 3),
	PROBLEM(0xFFD0403A, 4);

	private final int color;
	private final int priority;

	NetworkMarkerKind(int color, int priority) {
		this.color = color;
		this.priority = priority;
	}

	/** ARGB colour matching the mod's palette. */
	public int color() {
		return color;
	}

	/** RGB colour (without alpha) for map APIs that take 0xRRGGBB. */
	public int rgb() {
		return color & 0xFFFFFF;
	}

	/** Higher priority wins when two markers share the same block position. */
	public int priority() {
		return priority;
	}
}
