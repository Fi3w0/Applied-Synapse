package com.fiw.synapse.crafting.cpu;

import java.util.HashSet;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEKey;
import appeng.me.cluster.implementations.CraftingCPUCluster;

/** The only place that reads the internals of AE2's own crafting CPU. */
final class Ae2CpuReader implements CpuReader {
	@Override
	public boolean reads(ICraftingCPU cpu) {
		return cpu instanceof CraftingCPUCluster;
	}

	@Override
	public Set<AEKey> waitingFor(ICraftingCPU cpu) {
		Set<AEKey> keys = new HashSet<>();
		((CraftingCPUCluster) cpu).craftingLogic.getAllWaitingFor(keys);
		return keys;
	}

	@Override
	@Nullable
	public Object jobId(ICraftingCPU cpu) {
		var link = ((CraftingCPUCluster) cpu).craftingLogic.getLastLink();
		return link == null ? null : link.getCraftingID();
	}

	@Override
	@Nullable
	public Place place(ICraftingCPU cpu) {
		var cluster = (CraftingCPUCluster) cpu;
		return cluster.getLevel() == null ? null
				: new Place(cluster.getLevel(), cluster.getBoundsMin(), cluster.getBoundsMax());
	}
}
