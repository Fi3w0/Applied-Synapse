package com.fiw.synapse.core.ring;

/**
 * Server settings of the Charging Pylon.
 *
 * @param range blocks from the pylon to a player it charges
 * @param chargePerTick AE per tick for each item it charges, taken from the network
 * @param idlePower AE per tick the pylon uses on the network
 */
public record PylonSettings(int range, double chargePerTick, double idlePower) {
	public static final PylonSettings DEFAULT = new PylonSettings(6, 2_000, 2);
	/** Ticks between two charging rounds. */
	public static final int INTERVAL = 10;

	/** AE an item may take in one round: its rate for the ticks since the last round, capped by its room. */
	public double charge(double room, int ticks) {
		return Math.max(0, Math.min(room, chargePerTick * Math.max(1, ticks)));
	}
}
