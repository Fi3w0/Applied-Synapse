package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;

final class SearchedRowsTest {
	private int searches;
	private final SearchedRows<List<String>, String> rows = new SearchedRows<>((list, text) -> {
		searches++;
		return list.stream().filter(row -> row.contains(text)).toList();
	});

	@Test
	void searchesOnlyForANewListOrText() {
		List<String> list = List.of("iron", "gold");
		var first = rows.of(list, "");
		assertEquals(list, first);
		assertSame(first, rows.of(list, ""));
		assertEquals(1, searches);

		assertEquals(List.of("gold"), rows.of(list, "ol"));
		assertEquals(2, searches);

		// The server sent a new list.
		assertEquals(List.of("coal gold"), rows.of(List.of("coal gold", "tin"), "ol"));
		rows.of(list, "ol");
		assertEquals(4, searches);
	}
}
