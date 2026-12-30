package com.fiw.synapse.crafting.cpu;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEKey;

/** Reads what AE2's public API does not tell about one mod's kind of crafting CPU. */
public interface CpuReader {
	/** The blocks a crafting CPU is built of, both corners included. */
	record Place(Level level, BlockPos min, BlockPos max) {
	}

	/** Whether this reader knows this CPU. The other methods are asked only then. */
	boolean reads(ICraftingCPU cpu);

	/** What a running job waits to get back from its machines. */
	Set<AEKey> waitingFor(ICraftingCPU cpu);

	/** An id that is new for every job, or null without one. */
	@Nullable
	Object jobId(ICraftingCPU cpu);

	@Nullable
	Place place(ICraftingCPU cpu);

	/** Whether the player paused the job, for a CPU that leaves it out of its job status. */
	default boolean paused(ICraftingCPU cpu) {
		return false;
	}

	/**
	 * The multiblock behind this CPU. Some run many jobs on shared storage and show each job, and
	 * the storage left, as a CPU of its own: those all return the same object here.
	 */
	default Object computer(ICraftingCPU cpu) {
		return cpu;
	}
}
