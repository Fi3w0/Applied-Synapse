package com.fiw.synapse.neoforge;

import com.fiw.synapse.bus.FacedNetwork;

import net.minecraft.server.level.ServerLevel;

import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;

import appeng.api.AECapabilities;
import appeng.api.storage.MEStorage;
import appeng.parts.AEBasePart;
import appeng.parts.PartAdjacentApi;

/** {@link FacedNetwork} on AE2's ME storage capability and NeoForge's invalidation events. */
final class CapabilityFacedNetwork implements FacedNetwork {
	private final AEBasePart part;
	private final PartAdjacentApi<MEStorage> storage;
	/** A field, because the level only keeps a weak reference to it. */
	private final ICapabilityInvalidationListener listener;

	CapabilityFacedNetwork(AEBasePart part, Runnable changed) {
		this.part = part;
		this.storage = new PartAdjacentApi<>(part, AECapabilities.ME_STORAGE);
		this.listener = () -> {
			if (!PartAdjacentApi.isPartValid(part)) {
				return false;
			}
			changed.run();
			return true;
		};
	}

	@Override
	public MEStorage find() {
		return storage.find();
	}

	@Override
	public void watch() {
		if (part.getLevel() instanceof ServerLevel level) {
			level.registerCapabilityListener(part.getBlockEntity().getBlockPos().relative(part.getSide()), listener);
		}
	}
}
