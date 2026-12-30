package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

final class TopAmountsTest {
	private record Entry(int key, long amount) {
	}

	@Test
	void ignoresNothingStoredAndHandlesFewKeys() {
		TopAmounts<String> top = new TopAmounts<>(6);
		top.offer("none", 0);
		top.offer("negative", -5);
		top.offer("few", 1);
		top.offer("many", 9);
		assertEquals(List.of("many", "few"), top.keys());
		assertEquals(2, top.offered());
	}

	/** Same answer as a stable sort of everything, ties included. */
	@Test
	void agreesWithAFullSort() {
		Random random = new Random(7);
		for (int round = 0; round < 500; round++) {
			int limit = random.nextInt(8);
			TopAmounts<Integer> top = new TopAmounts<>(limit);
			List<Entry> all = new ArrayList<>();
			for (int key = random.nextInt(40); key > 0; key--) {
				Entry entry = new Entry(key, 1 + random.nextInt(10));
				all.add(entry);
				top.offer(entry.key(), entry.amount());
			}
			all.sort(Comparator.comparingLong(Entry::amount).reversed());
			assertEquals(all.stream().limit(limit).map(Entry::key).toList(), top.keys());
			assertEquals(all.size(), top.offered());
		}
	}
}
