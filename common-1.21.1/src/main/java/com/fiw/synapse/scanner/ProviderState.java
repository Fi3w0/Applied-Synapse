package com.fiw.synapse.scanner;

import org.jetbrains.annotations.Nullable;

import appeng.api.config.LockCraftingMode;
import appeng.api.inventories.InternalInventory;
import appeng.api.stacks.GenericStack;
import appeng.helpers.patternprovider.PatternProviderLogic;

/**
 * What the scanner asks a pattern provider, AE2's or another mod's.
 *
 * @param busy     it still holds inputs its machine did not take
 * @param lock     why it takes no new job
 * @param unlock   the result it waits for, if it is locked until one comes back
 * @param patterns its pattern slots
 */
public record ProviderState(boolean busy, LockCraftingMode lock, @Nullable GenericStack unlock,
		InternalInventory patterns) {
	static ProviderState of(PatternProviderLogic logic) {
		return new ProviderState(logic.isBusy(), logic.getCraftingLockedReason(), logic.getUnlockStack(),
				logic.getPatternInv());
	}
}
