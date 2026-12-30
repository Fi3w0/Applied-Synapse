package com.fiw.synapse.crafting.queue;

import java.util.UUID;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

/**
 * The player a job is being started for by a machine. AE2 only takes the owner from an online
 * player, and then also picks the CPU as for a player. {@code CraftingCpuLogicMixin} reads this
 * while AE2 starts the job. Server thread only.
 */
public final class JobOwner {
	@Nullable
	private static UUID current;

	private JobOwner() {
	}

	@Nullable
	public static UUID current() {
		return current;
	}

	/** Runs {@code start}; a job it starts belongs to {@code player}, or to nobody when null. */
	static <T> T with(@Nullable UUID player, Supplier<T> start) {
		current = player;
		try {
			return start.get();
		} finally {
			current = null;
		}
	}
}
