package com.fiw.synapse.crafting;

import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.grid.RealStock;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;

/**
 * Whether a finished plan still fits its network. AE2 deletes the ingredients it already took when one of them is
 * missing and nothing takes them back, and it starts a job whose pattern is gone, which then holds its CPU forever.
 */
public final class PlanCheck {
	public static boolean stillFits(IGrid grid, ICraftingPlan plan, IActionSource source) {
		var storage = grid.getStorageService().getInventory();
		RealStock real = new RealStock(grid, source);
		for (var used : plan.usedItems()) {
			long amount = used.getLongValue();
			// First as AE2 will ask for it: some storages give only whole buckets.
			if (storage.extract(used.getKey(), amount, Actionable.SIMULATE, source) < amount) {
				return false;
			}
			long seen = Saturated.wrapped(storage.extract(used.getKey(), Long.MAX_VALUE, Actionable.SIMULATE, source));
			if (real.least(used.getKey(), seen, false) < amount) {
				return false;
			}
		}
		var crafting = grid.getCraftingService();
		for (var pattern : plan.patternTimes().keySet()) {
			if (!crafting.getCraftingFor(pattern.getPrimaryOutput().what()).contains(pattern)) {
				return false;
			}
		}
		for (var emitted : plan.emittedItems()) {
			if (!crafting.canEmitFor(emitted.getKey())) {
				return false;
			}
		}
		return true;
	}

	private PlanCheck() {
	}
}
