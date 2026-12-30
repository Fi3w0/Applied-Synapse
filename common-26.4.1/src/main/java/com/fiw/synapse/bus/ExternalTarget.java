package com.fiw.synapse.bus;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.MEStorage;
import appeng.parts.automation.StackWorldBehaviors;

/**
 * The inventory a bus faces, seen as one AE storage per key type (items, fluids, and what
 * other mods add). The strategies keep AE2's capability caches; the wrappers are made fresh
 * for each operation so their counts are current.
 */
public final class ExternalTarget {
	private Map<AEKeyType, ExternalStorageStrategy> strategies;

	void reset() {
		strategies = null;
	}

	/** Storages by key type; empty when the face has no inventory. */
	public Map<AEKeyType, MEStorage> open(ServerLevel level, BlockPos host, Direction side, boolean extractableOnly) {
		if (strategies == null) {
			strategies = StackWorldBehaviors.createExternalStorageStrategies(level, host.relative(side),
					side.getOpposite());
		}
		Map<AEKeyType, MEStorage> storages = null;
		for (var entry : strategies.entrySet()) {
			MEStorage wrapper = entry.getValue().createWrapper(extractableOnly, () -> {
			});
			if (wrapper != null) {
				if (storages == null) {
					storages = new IdentityHashMap<>(2);
				}
				storages.put(entry.getKey(), wrapper);
			}
		}
		return storages == null ? Map.of() : storages;
	}
}
