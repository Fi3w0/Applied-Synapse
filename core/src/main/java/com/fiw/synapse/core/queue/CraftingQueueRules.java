package com.fiw.synapse.core.queue;

import java.util.ArrayList;
import java.util.List;

/** Pure rules for ordering, capping and validating queued crafting requests. */
public final class CraftingQueueRules {
	public static final int DEFAULT_MAX_QUEUE = 32;
	/** The longest queue the config allows and the screen is sent. */
	public static final int LONGEST_QUEUE = 128;
	public static final int DEFAULT_CHECK_INTERVAL = 10;
	public static final double DEFAULT_DISPATCH_ENERGY = 50.0;
	/** Most that one request may ask for, in the key's own units (items, buckets). */
	public static final long MAX_AMOUNT = 9_999_999L;
	/** Most craftables sent to the screen, so the sync packet stays bounded. */
	public static final int MAX_LISTED = 4096;

	private CraftingQueueRules() {
	}

	/** Whether a requested raw amount is acceptable for a key with {@code amountPerUnit} raw units per unit. */
	public static boolean validAmount(long amount, int amountPerUnit) {
		long unit = Math.max(1L, amountPerUnit);
		long max = MAX_AMOUNT > Long.MAX_VALUE / unit ? Long.MAX_VALUE : MAX_AMOUNT * unit;
		return amount >= 1 && amount <= max;
	}

	public static int clampMaxQueue(int maxQueue) {
		return Math.max(1, Math.min(LONGEST_QUEUE, maxQueue));
	}

	/**
	 * Classifies a freshly calculated crafting plan against the network's crafting CPUs.
	 * A job that needs more storage bytes than every active CPU on the network fails at once
	 * instead of waiting forever. With no CPU at all it waits: one that was
	 * there when the job was planned may only be unloaded or being rebuilt.
	 */
	public static QueueDecision classify(boolean simulation, long planBytes, long maxActiveCpuBytes,
			int totalActiveCpus, int busyActiveCpus) {
		if (totalActiveCpus <= 0) {
			return QueueDecision.WAIT_FOR_CPU;
		}
		if (!simulation && planBytes > maxActiveCpuBytes) {
			return QueueDecision.FAIL_TOO_BIG;
		}
		if (busyActiveCpus >= totalActiveCpus) {
			return QueueDecision.WAIT_FOR_CPU;
		}
		if (simulation) {
			return QueueDecision.FAIL_MISSING_ITEMS;
		}
		return QueueDecision.START_NOW;
	}

	/** Moves the element at {@code index} by {@code delta} (-1 up, +1 down), returning the new index. */
	public static <T> int move(List<T> items, int index, int delta) {
		if (index < 0 || index >= items.size()) {
			return -1;
		}
		int target = index + delta;
		if (target < 0 || target >= items.size() || target == index) {
			return index;
		}
		List<T> copy = new ArrayList<>(items);
		T element = copy.remove(index);
		copy.add(target, element);
		items.clear();
		items.addAll(copy);
		return target;
	}
}
