package com.fiw.synapse.core;

import java.util.List;
import java.util.function.BiFunction;

/**
 * The rows of a list that match a search. A screen asks every frame, so the answer is kept until
 * the list it comes from is another one or the search changes.
 */
public final class SearchedRows<S, R> {
	private final BiFunction<S, String, List<R>> search;
	private S source;
	private String query;
	private List<R> rows = List.of();

	public SearchedRows(BiFunction<S, String, List<R>> search) {
		this.search = search;
	}

	/** {@code from} counts as changed when it is another object, so it must never change itself. */
	public List<R> of(S from, String text) {
		if (from != source || !text.equals(query)) {
			rows = search.apply(from, text);
			source = from;
			query = text;
		}
		return rows;
	}
}
