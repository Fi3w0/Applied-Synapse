package com.fiw.synapse.core;

/**
 * Server settings of the Rule buses.
 *
 * @param operationsMultiplier how many times AE2's items per operation a Rule Import or Export Bus moves
 * @param scanLimit            stored keys a Rule Export Bus looks at in one operation
 * @param energyPerItem        extra AE per item moved, on top of AE2's own storage cost
 * @param regulatorDefault     N of a Regulator Card that was never set
 */
public record RuleBusSettings(int operationsMultiplier, int scanLimit, double energyPerItem, int regulatorDefault) {
	public static final int MAX_MULTIPLIER = 16;
	public static final RuleBusSettings DEFAULT = new RuleBusSettings(8, 4096, 0.05, 64);

	public RuleBusSettings {
		operationsMultiplier = Math.max(1, Math.min(MAX_MULTIPLIER, operationsMultiplier));
		scanLimit = Math.max(1, scanLimit);
		energyPerItem = Math.max(0, energyPerItem);
		regulatorDefault = Math.max(0, regulatorDefault);
	}

	/** AE2's operations for a number of Speed Cards (1, 8, 32, 64, 96) times the multiplier. */
	public int operations(int speedCards) {
		int base = switch (Math.max(0, Math.min(4, speedCards))) {
			case 0 -> 1;
			case 1 -> 8;
			case 2 -> 32;
			case 3 -> 64;
			default -> 96;
		};
		return base * operationsMultiplier;
	}
}
