package com.fiw.synapse.grid;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IEnergySource;
import appeng.me.energy.StoredEnergyAmount;

/** All or nothing payments of AE from a network. */
public final class GridEnergy {
	/** The shortfall AE2 forgives as well: many cells add up to a hair less than what they hold. */
	private static final double TOLERANCE = 0.01;

	private GridEnergy() {
	}

	/** Whether the network can pay {@code amount} now. Takes nothing. */
	public static boolean has(IEnergySource energy, double amount) {
		return energy.extractAEPower(amount, Actionable.SIMULATE, PowerMultiplier.CONFIG) >= amount - TOLERANCE;
	}

	/** Takes {@code amount}, for work that {@link #has} already allowed. */
	public static void spend(IEnergySource energy, double amount) {
		draw(energy, amount, PowerMultiplier.CONFIG);
	}

	/**
	 * Takes up to {@code amount} and returns what came. An Energy Cell gives nothing at all for less than a
	 * millionth of an AE, and some AE2 versions (26.2.1) then drop it from the network as if it were empty.
	 */
	public static double draw(IEnergySource energy, double amount, PowerMultiplier multiplier) {
		return multiplier.multiply(amount) < StoredEnergyAmount.MIN_AMOUNT ? 0
				: energy.extractAEPower(amount, Actionable.MODULATE, multiplier);
	}

	/** Takes {@code amount}, or nothing when the network holds less. */
	public static boolean pay(IEnergySource energy, double amount) {
		if (!has(energy, amount)) {
			return false;
		}
		spend(energy, amount);
		return true;
	}
}
