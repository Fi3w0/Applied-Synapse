package com.fiw.synapse.core.queue;

/** Outcome of evaluating a queued crafting job's calculated plan against the network's CPUs. */
public enum QueueDecision {
	START_NOW,
	WAIT_FOR_CPU,
	FAIL_MISSING_ITEMS,
	FAIL_TOO_BIG
}
