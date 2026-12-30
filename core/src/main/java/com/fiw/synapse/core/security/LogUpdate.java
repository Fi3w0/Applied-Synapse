package com.fiw.synapse.core.security;

import java.util.ArrayList;
import java.util.List;

/**
 * What changed in a log since a screen last got it: the lines in front, and which of the lines the screen
 * already has follow them. A long log changes all the time on a working base, but only at its newest end.
 *
 * @param first the lines the screen does not have, newest first
 * @param from  the first line of the old log that stays
 * @param kept  how many of them stay
 */
public record LogUpdate<K>(List<LogEntry<K>> first, int from, int kept) {
	/** Both lists newest first. Lines are compared as objects, since a log replaces each line that changes. */
	public static <K> LogUpdate<K> between(List<LogEntry<K>> before, List<LogEntry<K>> now) {
		int end = now.isEmpty() ? -1 : lastPlace(before, now.get(now.size() - 1));
		int kept = 0;
		while (kept <= end && kept < now.size() && before.get(end - kept) == now.get(now.size() - 1 - kept)) {
			kept++;
		}
		return new LogUpdate<>(List.copyOf(now.subList(0, now.size() - kept)), end - kept + 1, kept);
	}

	private static int lastPlace(List<?> lines, Object line) {
		for (int i = lines.size() - 1; i >= 0; i--) {
			if (lines.get(i) == line) {
				return i;
			}
		}
		return -1;
	}

	/** The new log, from the old one. Lines the old one does not have are left out. */
	public List<LogEntry<K>> applyTo(List<LogEntry<K>> before) {
		int start = Math.max(0, Math.min(before.size(), from));
		int end = (int) Math.max(start, Math.min(before.size(), (long) start + kept));
		List<LogEntry<K>> now = new ArrayList<>(first.size() + end - start);
		now.addAll(first);
		now.addAll(before.subList(start, end));
		return List.copyOf(now);
	}
}
