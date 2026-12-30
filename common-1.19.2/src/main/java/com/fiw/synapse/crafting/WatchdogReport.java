package com.fiw.synapse.crafting;

import org.jetbrains.annotations.Nullable;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/**
 * What the watchdog last saw: the job that has gone longest without change, what it waits
 * for, and since how long. {@code job} is null when no watched job runs; {@code waitingFor}
 * is null when the job waits for nothing, which means no pattern could be pushed.
 */
public record WatchdogReport(int running, @Nullable GenericStack job, @Nullable AEKey waitingFor,
		long ticks, boolean stuck) {
	public static final WatchdogReport IDLE = new WatchdogReport(0, null, null, 0, false);
}
