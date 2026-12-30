package com.fiw.synapse.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Stall timer of the Crafting Watchdog. A job counts as stuck while its progress and the set
 * of things it waits for stay the same. Any change, a pause, a new job on the same CPU or
 * the job ending resets its timer.
 *
 * @param <J> what identifies a job (a crafting CPU)
 * @param <I> what a job waits for (an item or fluid)
 */
public final class StallTracker<J, I> {
	public static final int DEFAULT_SECONDS = 60;
	public static final int MIN_SECONDS = 1;
	public static final int MAX_SECONDS = 3600;

	/**
	 * What a job looks like at one check. A paused job is never stuck. {@code jobKey} and
	 * {@code elapsedNanos} distinguish a replacement job started on the same CPU between two
	 * polls: a changed key or an elapsed time that went backwards resets the stall timer.
	 */
	public record Snapshot<I>(long progress, Set<I> waitingFor, boolean paused,
			Object jobKey, long elapsedNanos) {
		public Snapshot(long progress, Set<I> waitingFor, boolean paused) {
			this(progress, waitingFor, paused, null, 0L);
		}

		public Snapshot {
			waitingFor = Set.copyOf(waitingFor);
		}

		boolean sameStallAs(Snapshot<I> previous) {
			return progress == previous.progress
					&& paused == previous.paused
					&& waitingFor.equals(previous.waitingFor)
					&& Objects.equals(jobKey, previous.jobKey)
					&& elapsedNanos >= previous.elapsedNanos;
		}
	}

	/** The longest-stuck job and for how many ticks nothing changed. */
	public record Stall<J, I>(J job, Set<I> waitingFor, long ticks) {
	}

	private final Map<J, Entry<I>> jobs = new HashMap<>();

	private static final class Entry<I> {
		private Snapshot<I> last;
		private long ticks;

		private Entry(Snapshot<I> last) {
			this.last = last;
		}
	}

	/**
	 * Records one check of every running job. Jobs missing from {@code now} have ended and are
	 * forgotten.
	 */
	public void update(Map<J, Snapshot<I>> now, long elapsedTicks) {
		jobs.keySet().retainAll(now.keySet());
		now.forEach((job, snapshot) -> {
			Entry<I> entry = jobs.get(job);
			if (entry == null) {
				jobs.put(job, new Entry<>(snapshot));
			} else if (snapshot.paused() || !snapshot.sameStallAs(entry.last)) {
				entry.last = snapshot;
				entry.ticks = 0;
			} else {
				entry.last = snapshot;
				entry.ticks += elapsedTicks;
			}
		});
	}

	/** The job that has gone longest without change, if any job is running. */
	public Optional<Stall<J, I>> longest() {
		Stall<J, I> best = null;
		for (var e : jobs.entrySet()) {
			Entry<I> entry = e.getValue();
			if (entry.last.paused()) {
				continue;
			}
			if (best == null || entry.ticks > best.ticks()) {
				best = new Stall<>(e.getKey(), entry.last.waitingFor(), entry.ticks);
			}
		}
		return Optional.ofNullable(best);
	}

	/** Every running job that is not paused, with how long it has gone without change. */
	public List<Stall<J, I>> stalls() {
		List<Stall<J, I>> all = new ArrayList<>();
		jobs.forEach((job, entry) -> {
			if (!entry.last.paused()) {
				all.add(new Stall<>(job, entry.last.waitingFor(), entry.ticks));
			}
		});
		return all;
	}

	public int running() {
		return jobs.size();
	}

	public void clear() {
		jobs.clear();
	}

	/** True when a stall has lasted at least the given number of seconds. */
	public static boolean isStuck(long ticks, int seconds) {
		return ticks >= seconds * 20L;
	}

	public static int clampSeconds(long seconds) {
		return (int) Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, seconds));
	}
}
