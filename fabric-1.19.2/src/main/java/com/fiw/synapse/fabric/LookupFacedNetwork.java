package com.fiw.synapse.fabric;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.FacedNetwork;

import appeng.api.networking.security.IActionSource;
import appeng.api.storage.IStorageMonitorableAccessor;
import appeng.api.storage.MEStorage;
import appeng.parts.AEBasePart;
import appeng.parts.PartAdjacentApi;

/**
 * {@link FacedNetwork} on AE2's ME storage lookup. Fabric's lookups are asked anew every time, so there is no
 * inventory that goes bad while somebody holds it: a block that changes updates its neighbours.
 */
final class LookupFacedNetwork implements FacedNetwork {
	private final PartAdjacentApi<IStorageMonitorableAccessor> storage;
	private final IActionSource source;
	@Nullable
	private MEStorage found;

	LookupFacedNetwork(AEBasePart part, Runnable changed) {
		this.storage = new PartAdjacentApi<>(part, IStorageMonitorableAccessor.SIDED);
		this.source = IActionSource.ofMachine(part);
	}

	@Override
	public MEStorage find() {
		found = network();
		return found;
	}

	@Override
	public boolean isAnother() {
		return network() != found;
	}

	@Nullable
	private MEStorage network() {
		IStorageMonitorableAccessor faced = storage.find();
		return faced == null ? null : faced.getInventory(source);
	}

	@Override
	public void watch() {
	}
}
