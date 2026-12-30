package com.fiw.synapse.core;

/**
 * A time in the two units a player reads at a glance: 45s, 20m 34s, 3h 5m, 14d 6h. Rounded down.
 * {@code small} is 0 when the time has no smaller part worth showing.
 */
public record ElapsedTime(Unit unit, long big, long small) {
	private static final long MINUTE = 60;
	private static final long HOUR = 60 * MINUTE;
	private static final long DAY = 24 * HOUR;

	public enum Unit {
		SECONDS,
		MINUTES,
		HOURS,
		DAYS
	}

	public static ElapsedTime ofSeconds(long seconds) {
		long time = Math.max(0, seconds);
		if (time < MINUTE) {
			return new ElapsedTime(Unit.SECONDS, time, 0);
		}
		if (time < HOUR) {
			return new ElapsedTime(Unit.MINUTES, time / MINUTE, time % MINUTE);
		}
		if (time < DAY) {
			return new ElapsedTime(Unit.HOURS, time / HOUR, time % HOUR / MINUTE);
		}
		return new ElapsedTime(Unit.DAYS, time / DAY, time % DAY / HOUR);
	}
}
