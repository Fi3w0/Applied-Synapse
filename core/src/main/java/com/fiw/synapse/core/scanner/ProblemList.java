package com.fiw.synapse.core.scanner;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Picks and orders scanner problems for the outlines and for the chat report. */
public final class ProblemList {
	private ProblemList() {
	}

	/**
	 * The problems within {@code range} blocks of a point, nearest first, at most {@code limit}.
	 * These are the ones the client outlines.
	 */
	public static <T> List<T> nearest(List<T> problems, Function<T, ProblemBox> box, double x, double y,
			double z, int range, int limit) {
		double rangeSq = (double) range * range;
		return problems.stream()
				.filter(p -> box.apply(p).distanceSq(x, y, z) <= rangeSq)
				.sorted(Comparator.comparingDouble(p -> box.apply(p).distanceSq(x, y, z)))
				.limit(limit)
				.toList();
	}

	/** Most urgent kind first, then nearest first: the order of the chat report. */
	public static <T> List<T> byUrgency(List<T> problems, Function<T, ProblemBox> box, double x, double y,
			double z) {
		return problems.stream()
				.sorted(Comparator.<T>comparingInt(p -> box.apply(p).kind().ordinal())
						.thenComparingDouble(p -> box.apply(p).distanceSq(x, y, z)))
				.toList();
	}

	/** How many problems of each kind, in {@link ProblemKind} order, leaving out kinds with none. */
	public static <T> Map<ProblemKind, Integer> counts(List<T> problems, Function<T, ProblemBox> box) {
		Map<ProblemKind, Integer> counts = new EnumMap<>(ProblemKind.class);
		for (T p : problems) {
			counts.merge(box.apply(p).kind(), 1, Integer::sum);
		}
		return counts;
	}
}
