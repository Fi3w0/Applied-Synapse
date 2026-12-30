package com.fiw.synapse.neoforge.integration;

import java.util.HashSet;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.crafting.cpu.CpuReader;

import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPUCluster;
import net.pedroksl.advanced_ae.common.entities.AdvCraftingBlockEntity;

import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEKey;

/**
 * Advanced AE's Quantum Computer, the only class that touches it. One computer runs many jobs:
 * each is a CPU of the size of its job, and one more CPU stands for the storage that is left.
 */
final class AdvancedAeCpus implements CpuReader {
	@Override
	public boolean reads(ICraftingCPU cpu) {
		return cpu instanceof AdvCraftingCPU;
	}

	@Override
	public Set<AEKey> waitingFor(ICraftingCPU cpu) {
		Set<AEKey> keys = new HashSet<>();
		((AdvCraftingCPU) cpu).craftingLogic.getAllWaitingFor(keys);
		return keys;
	}

	@Override
	@Nullable
	public Object jobId(ICraftingCPU cpu) {
		var link = ((AdvCraftingCPU) cpu).craftingLogic.getLastLink();
		return link == null ? null : link.getCraftingID();
	}

	@Override
	public boolean paused(ICraftingCPU cpu) {
		return ((AdvCraftingCPU) cpu).craftingLogic.isJobSuspended();
	}

	@Override
	@Nullable
	public Place place(ICraftingCPU cpu) {
		AdvCraftingCPUCluster cluster = cluster(cpu);
		return cluster == null || cluster.getLevel() == null ? null
				: new Place(cluster.getLevel(), cluster.getBoundsMin(), cluster.getBoundsMax());
	}

	@Override
	public Object computer(ICraftingCPU cpu) {
		AdvCraftingCPUCluster cluster = cluster(cpu);
		return cluster == null ? cpu : cluster;
	}

	/** The CPU keeps its computer to itself, but acts in the name of the computer's core block. */
	@Nullable
	private static AdvCraftingCPUCluster cluster(ICraftingCPU cpu) {
		return ((AdvCraftingCPU) cpu).getSrc().machine().orElse(null) instanceof AdvCraftingBlockEntity core
				? core.getCluster() : null;
	}
}
