package com.fiw.synapse.neoforge.integration;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.scanner.ProviderState;

import net.pedroksl.advanced_ae.common.helpers.AutoCraftingContainer;
import net.pedroksl.advanced_ae.common.logic.AdvPatternProviderLogicHost;

import appeng.api.config.LockCraftingMode;

/** Advanced AE's pattern providers for the Network Scanner. They share nothing with AE2's but the look. */
final class AdvancedAeProviders {
	@Nullable
	static ProviderState of(Object device) {
		if (device instanceof AutoCraftingContainer crafter) {
			// The Quantum Crafter works on its own: nothing is pushed to it and nothing locks it.
			return new ProviderState(false, LockCraftingMode.NONE, null, crafter.getTerminalPatternInventory());
		}
		if (!(device instanceof AdvPatternProviderLogicHost host)) {
			return null;
		}
		var logic = host.getLogic();
		return new ProviderState(logic.isBusy(), logic.getCraftingLockedReason(), logic.getUnlockStack(),
				logic.getPatternInv());
	}

	private AdvancedAeProviders() {
	}
}
