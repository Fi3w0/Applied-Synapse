package com.fiw.synapse.bus;

import com.fiw.synapse.grid.GridEnergy;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.stacks.AEKey;

/** The Rule buses' extra AE per item moved, on top of what AE2 charges for storage. */
final class BusEnergy {
	private BusEnergy() {
	}

	/** Cuts an amount down to what the network can pay for: the extra, and what AE2 charges for the storage. */
	static long limit(IEnergySource energy, long amount, AEKey key) {
		// Asked as a whole first: AE2 hands out nothing at all for a price under a millionth of an AE.
		if (BusContent.settings.get().energyPerItem() <= 0 || amount <= 0 || GridEnergy.has(energy, price(amount, key))) {
			return amount;
		}
		double available = energy.extractAEPower(price(amount, key), Actionable.SIMULATE, PowerMultiplier.CONFIG) + 1e-9;
		long paid = 0;
		long unpaid = amount;
		while (unpaid - paid > 1) {
			long half = paid + (unpaid - paid) / 2;
			if (price(half, key) <= available) {
				paid = half;
			} else {
				unpaid = half;
			}
		}
		return paid;
	}

	private static double price(long amount, AEKey key) {
		return extra(amount, key.getAmountPerUnit()) + amount / (double) Math.max(1, key.getAmountPerOperation());
	}

	/** One unit is an item, or a bucket of a fluid ({@code perUnit} amount units); one that was started counts once. */
	private static double extra(long amount, long perUnit) {
		return BusContent.settings.get().energyPerItem() * Math.max(1, amount / Math.max(1, perUnit));
	}

	/** Takes the extra for an amount that was moved. */
	static void charge(IEnergySource energy, long amount, long perUnit) {
		if (amount > 0) {
			GridEnergy.spend(energy, extra(amount, perUnit));
		}
	}
}
