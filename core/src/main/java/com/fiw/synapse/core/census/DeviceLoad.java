package com.fiw.synapse.core.census;

import java.util.Comparator;
import java.util.Locale;

/** Aggregated ticking load for one kind of device on an ME network. */
public record DeviceLoad(String name, int count, int awakeCount, int fastestRate, long avgNanos) {
	public static final Comparator<DeviceLoad> BUSIEST_FIRST = Comparator
			.comparingLong(DeviceLoad::avgNanos).reversed()
			.thenComparing(Comparator.comparingDouble(DeviceLoad::busyScore).reversed())
			.thenComparing(Comparator.comparingInt(DeviceLoad::awakeCount).reversed())
			.thenComparing(Comparator.comparingInt(DeviceLoad::count).reversed())
			.thenComparing(DeviceLoad::name, String.CASE_INSENSITIVE_ORDER);

	public DeviceLoad {
		if (name == null || name.isBlank()) {
			name = "Unknown";
		}
		if (count < 0 || awakeCount < 0 || fastestRate < 0 || avgNanos < 0) {
			throw new IllegalArgumentException("Device load counters must not be negative");
		}
	}

	/** Heuristic load score when AE2 tick timing is off: awake devices divided by fastest tick interval. */
	public double busyScore() {
		if (avgNanos > 0) {
			return avgNanos;
		}
		if (awakeCount <= 0 || fastestRate <= 0) {
			return 0.0;
		}
		return awakeCount * 1000.0 / fastestRate;
	}

	public boolean isBusy() {
		return awakeCount > 0 || avgNanos > 0;
	}

	/** Formats a short summary such as {@code 3x ME Import Bus (1/5t)} or {@code 2x ME Stock Keeper (42us)}. */
	public String format(boolean timingEnabled) {
		if (timingEnabled && avgNanos > 0) {
			return count + "x " + name + " (" + formatDuration(avgNanos) + ")";
		}
		if (awakeCount > 0 && fastestRate > 0) {
			return awakeCount + "x " + name + " (1/" + fastestRate + "t)";
		}
		return count + "x " + name;
	}

	public static String formatDuration(long nanos) {
		if (nanos >= 1_000_000L) {
			return String.format(Locale.ROOT, "%.1fms", nanos / 1_000_000.0);
		}
		long micros = Math.max(1L, Math.round(nanos / 1_000.0));
		return micros + "us";
	}
}
