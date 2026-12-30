package com.fiw.synapse.core.scanner;

/**
 * What the Network Scanner reports, most urgent first. Each kind has its own outline colour
 * (ARGB) and a lang key suffix ({@code scanner.applied_synapse.problem.<key>}).
 */
public enum ProblemKind {
	NO_CHANNEL("no_channel", 0xFFFF3B3B),
	BROKEN_PATTERN("broken_pattern", 0xFFFF4FD8),
	CRAFTING_STUCK("crafting_stuck", 0xFFFF9A1F),
	PROVIDER_BLOCKED("provider_blocked", 0xFFFFE23B),
	BUS_STUCK("bus_stuck", 0xFFB57BFF),
	PROVIDER_WAITING("provider_waiting", 0xFF5FC8FF),
	UNLOADED("unloaded", 0xFFB4B4B4);

	private final String key;
	private final int color;

	ProblemKind(String key, int color) {
		this.key = key;
		this.color = color;
	}

	public String key() {
		return key;
	}

	public int color() {
		return color;
	}

	/** The kind with this ordinal, or {@link #UNLOADED} for a value from a newer version. */
	public static ProblemKind byId(int id) {
		ProblemKind[] all = values();
		return id >= 0 && id < all.length ? all[id] : UNLOADED;
	}
}
