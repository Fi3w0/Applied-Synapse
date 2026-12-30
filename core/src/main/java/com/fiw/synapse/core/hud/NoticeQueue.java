package com.fiw.synapse.core.hud;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows notices one at a time. An urgent one cuts in; the rest wait in order. A notice with
 * the same key as one shown or waiting replaces it, so repeats do not pile up.
 */
public final class NoticeQueue<T> {
	/** How many may wait; the oldest calm one gives way. */
	private static final int MAX_WAITING = 4;

	private record Notice<T>(String key, T content, boolean urgent, long duration) {
	}

	private final List<Notice<T>> waiting = new ArrayList<>();
	private Notice<T> shown;
	private long since;

	public void add(String key, T content, boolean urgent, long duration, long now) {
		Notice<T> notice = new Notice<>(key, content, urgent, duration);
		if (current(now) != null && shown.key().equals(key)) {
			shown = notice;
			// Stays open and counts again from after its opening.
			since = Math.max(since, now - Math.min(duration, now - since) / 2);
			return;
		}
		for (int i = 0; i < waiting.size(); i++) {
			if (waiting.get(i).key().equals(key)) {
				waiting.set(i, notice);
				return;
			}
		}
		if (urgent && shown != null && !shown.urgent()) {
			show(notice, now);
			return;
		}
		if (waiting.size() == MAX_WAITING) {
			int calm = 0;
			while (calm < waiting.size() - 1 && waiting.get(calm).urgent()) {
				calm++;
			}
			waiting.remove(calm);
		}
		waiting.add(notice);
	}

	/** Whether a notice with this key is shown or waiting. */
	public boolean holds(String key, long now) {
		return current(now) != null && shown.key().equals(key) || waiting.stream().anyMatch(n -> n.key().equals(key));
	}

	/** The notice to draw now, or null. */
	public T current(long now) {
		if (shown != null && now - since >= shown.duration()) {
			shown = null;
		}
		if (shown == null && !waiting.isEmpty()) {
			int next = 0;
			for (int i = 0; i < waiting.size(); i++) {
				if (waiting.get(i).urgent()) {
					next = i;
					break;
				}
			}
			show(waiting.remove(next), now);
		}
		return shown == null ? null : shown.content();
	}

	/** Milliseconds the current notice has been up. */
	public long age(long now) {
		return shown == null ? 0 : now - since;
	}

	/** Milliseconds the current notice has left. */
	public long left(long now) {
		return shown == null ? 0 : shown.duration() - (now - since);
	}

	public void clear() {
		waiting.clear();
		shown = null;
	}

	private void show(Notice<T> notice, long now) {
		shown = notice;
		since = now;
	}
}
