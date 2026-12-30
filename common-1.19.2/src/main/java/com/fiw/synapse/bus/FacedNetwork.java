package com.fiw.synapse.bus;

import org.jetbrains.annotations.Nullable;

import appeng.api.storage.MEStorage;
import appeng.parts.AEBasePart;

/**
 * The faced block as AE2's own storage bus sees it before it looks for plain inventories: an
 * ME network or ME inventory offered straight to storage buses (an ME Interface, an ME Chest).
 * The loader module implements it, because it needs the loader's block capabilities.
 */
public interface FacedNetwork {
	/** The storage the faced block offers, or null when it offers none or does not tick. */
	@Nullable
	MEStorage find();

	/** Whether {@link #find} would now answer with another storage than the last time. */
	boolean isAnother();

	/** Starts watching the faced block. Call when the part is added to the world. */
	void watch();

	interface Factory {
		/** {@code changed} runs whenever the faced block's inventories may be different ones. */
		FacedNetwork create(AEBasePart part, Runnable changed);
	}
}
