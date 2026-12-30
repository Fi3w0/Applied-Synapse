package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.jupiter.api.Test;

final class NamedOrderTest {
	private record Row(int group, String name, int place) {
	}

	private static final Comparator<Row> GROUP = Comparator.comparingInt(Row::group);
	private static final Comparator<Row> PLACE = Comparator.comparingInt(Row::place);

	@Test
	void agreesWithAPlainSortAndAsksForEachNameOnce() {
		Random random = new Random(11);
		List<Row> rows = new ArrayList<>();
		for (int i = 0; i < 300; i++) {
			rows.add(new Row(random.nextInt(4), (random.nextBoolean() ? "Name " : "name ") + random.nextInt(9), i));
		}
		int[] asked = { 0 };
		List<Row> sorted = NamedOrder.sorted(rows, GROUP, row -> {
			asked[0]++;
			return row.name();
		}, PLACE);
		assertEquals(rows.stream().sorted(GROUP.thenComparing(row -> row.name().toLowerCase(Locale.ROOT))
				.thenComparing(PLACE)).toList(), sorted);
		assertEquals(rows.size(), asked[0]);
	}
}
