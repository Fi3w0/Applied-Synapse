package com.fiw.synapse.neoforge.gametest;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.sun.management.ThreadMXBean;

/** Times a piece of work and counts the bytes it allocates on this thread. */
public final class PerfMeter {
	private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();
	private static final String ONLY = System.getProperty("applied_synapse.perf", "true");
	private static final long WARM_NANOS = 400_000_000L;
	private static final long RUN_NANOS = 300_000_000L;

	private final List<String> lines = new ArrayList<>();

	/**
	 * Bytes allocated by one run, after a few runs to fill caches. It is the middle one of five runs:
	 * now and then Java switches to newly compiled code in the middle of a run, which adds some.
	 */
	public static long bytes(Runnable work) {
		for (int i = 0; i < 5; i++) {
			work.run();
		}
		long[] seen = new long[5];
		for (int i = 0; i < seen.length; i++) {
			seen[i] = once(work);
		}
		Arrays.sort(seen);
		return seen[seen.length / 2];
	}

	/** Bytes allocated by a single run, for work that may run only once in a tick. */
	static long once(Runnable work) {
		long before = THREADS.getCurrentThreadAllocatedBytes();
		work.run();
		return THREADS.getCurrentThreadAllocatedBytes() - before;
	}

	/** Nanoseconds of one run in the fastest of many short batches, so a busy machine hardly shows. */
	static long fastest(Runnable work) {
		loop(work, WARM_NANOS / 4);
		long best = Long.MAX_VALUE;
		for (int batch = 0; batch < 200; batch++) {
			long start = System.nanoTime();
			for (int i = 0; i < 50; i++) {
				work.run();
			}
			best = Math.min(best, (System.nanoTime() - start) / 50);
		}
		return best;
	}

	/** Runs only the work whose name contains the text of {@code -Pperf=text}; all of it with {@code true}. */
	public void measure(String name, Runnable work) {
		if (!ONLY.equals("true") && !name.contains(ONLY)) {
			return;
		}
		loop(work, WARM_NANOS);
		long bytes = THREADS.getCurrentThreadAllocatedBytes();
		long start = System.nanoTime();
		long runs = loop(work, RUN_NANOS);
		long nanos = System.nanoTime() - start;
		bytes = THREADS.getCurrentThreadAllocatedBytes() - bytes;
		add(name, nanos / runs, bytes / runs);
	}

	private static long loop(Runnable work, long nanos) {
		long end = System.nanoTime() + nanos;
		long runs = 0;
		do {
			work.run();
			runs++;
		} while (System.nanoTime() < end);
		return runs;
	}

	/** For work that may run only once in a tick: call {@link #run} each tick, then {@link #done}. */
	final class PerTick {
		private final String name;
		private final int warm;
		private int runs;
		private long nanos;
		private long bytes;

		PerTick(String name, int warm) {
			this.name = name;
			this.warm = warm;
		}

		void run(Runnable work) {
			long allocated = THREADS.getCurrentThreadAllocatedBytes();
			long start = System.nanoTime();
			work.run();
			if (++runs > warm) {
				nanos += System.nanoTime() - start;
				bytes += THREADS.getCurrentThreadAllocatedBytes() - allocated;
			}
		}

		void done() {
			add(name, nanos / Math.max(1, runs - warm), bytes / Math.max(1, runs - warm));
		}
	}

	private void add(String name, long nanos, long bytes) {
		lines.add(String.format(Locale.ROOT, "PERF %-34s %10.2f us %10d B", name, nanos / 1000.0, bytes));
	}

	public List<String> lines() {
		return lines;
	}
}
