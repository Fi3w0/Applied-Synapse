package com.fiw.synapse.core;

/**
 * Server settings of the ME Stock Keeper.
 *
 * @param intervalTicks ticks between two passes over the rules
 * @param margin        loose items kept above the target and never compressed
 * @param energyPerItem AE spent for each item a craft uses
 * @param craftTicks    ticks one craft of the built-in crafter takes with no Speed Card
 */
public record StockSettings(int intervalTicks, int margin, double energyPerItem, int craftTicks) {
	/** A Molecular Assembler without cards needs about half of the craft time. */
	public static final StockSettings DEFAULT = new StockSettings(100, 16, 1.0, 20);

	public StockSettings {
		if (intervalTicks < 1 || margin < 0 || energyPerItem < 0 || craftTicks < 1) {
			throw new IllegalArgumentException("invalid Stock Keeper settings");
		}
	}

	/** Ticks of one craft: the base time divided by one plus the Speed Cards. */
	public int craftTime(int speedCards) {
		return Math.max(1, craftTicks / (1 + Math.max(0, speedCards)));
	}
}
