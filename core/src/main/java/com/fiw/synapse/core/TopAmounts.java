package com.fiw.synapse.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the keys with the largest amounts out of many, without copying or sorting them all.
 * Largest first; of two equal amounts, the one offered first.
 */
public final class TopAmounts<K> {
	private final List<K> keys;
	private final long[] amounts;
	private int offered;

	public TopAmounts(int limit) {
		keys = new ArrayList<>(limit);
		amounts = new long[limit];
	}

	/** Offers a key once. Amounts of zero or less are ignored. */
	public void offer(K key, long amount) {
		if (amount <= 0) {
			return;
		}
		offered++;
		int size = keys.size();
		if (size == amounts.length && (size == 0 || amount <= amounts[size - 1])) {
			return;
		}
		if (size == amounts.length) {
			keys.remove(size - 1);
			size--;
		}
		int at = size;
		while (at > 0 && amount > amounts[at - 1]) {
			amounts[at] = amounts[at - 1];
			at--;
		}
		amounts[at] = amount;
		keys.add(at, key);
	}

	/** How many keys with an amount were offered. */
	public int offered() {
		return offered;
	}

	public List<K> keys() {
		return List.copyOf(keys);
	}
}
