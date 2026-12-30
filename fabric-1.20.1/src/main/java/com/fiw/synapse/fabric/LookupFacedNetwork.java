package com.fiw.synapse.fabric;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.FacedNetwork;

import appeng.api.storage.MEStorage;
import appeng.parts.AEBasePart;
import appeng.parts.PartAdjacentApi;

/**
 * {@link FacedNetwork} on AE2's ME storage lookup. Fabric's lookups are asked anew every time, so there is no
 * inventory that goes bad while somebody holds it: a block that changes updates its neighbours.
 */
final class LookupFacedNetwork implements FacedNetwork {
	private final PartAdjacentApi<MEStorage> storage;
	@Nullable
	private MEStorage found;

	LookupFacedNetwork(AEBasePart part, Runnable changed) {
		this.storage = new PartAdjacentApi<>(part, MEStorage.SIDED);
	}

	@Override
	public MEStorage find() {
		found = storage.find();
		return found;
	}

	@Override
	public boolean isAnother() {
		return storage.find() != found;
	}

	@Override
	public void watch() {
	}
}
