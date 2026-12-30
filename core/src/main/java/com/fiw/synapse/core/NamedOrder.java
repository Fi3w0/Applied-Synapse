package com.fiw.synapse.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Sorts rows by a name that takes work to find out. Each row is asked for its name once. */
public final class NamedOrder {
	private record Named<T>(T row, String name) {
	}

	private NamedOrder() {
	}

	/** By {@code before}, then by name without regard to case, then by {@code after}. */
	public static <T> List<T> sorted(List<T> rows, Comparator<? super T> before, Function<? super T, String> name,
			Comparator<? super T> after) {
		List<Named<T>> named = new ArrayList<>(rows.size());
		for (T row : rows) {
			named.add(new Named<>(row, name.apply(row).toLowerCase(Locale.ROOT)));
		}
		named.sort((a, b) -> {
			int order = before.compare(a.row, b.row);
			if (order == 0) {
				order = a.name.compareTo(b.name);
			}
			return order != 0 ? order : after.compare(a.row, b.row);
		});
		List<T> sorted = new ArrayList<>(named.size());
		for (Named<T> entry : named) {
			sorted.add(entry.row);
		}
		return List.copyOf(sorted);
	}
}
