package com.fiw.synapse.core.hud;

/**
 * Goes off once when a level falls under a limit, and is armed again only after the level has
 * climbed well over it, so a level hovering at the limit does not ring all the time.
 */
public final class LowAlarm {
	private final double limit;
	private final double rearm;
	private boolean armed;
	private boolean started;

	public LowAlarm(double limit, double rearm) {
		this.limit = limit;
		this.rearm = rearm;
	}

	/** Takes the current level, 0 to 1. True when the alarm goes off. */
	public boolean update(double level) {
		if (!started) {
			// Already low at the start is no news.
			started = true;
			armed = level >= limit;
			return false;
		}
		if (level >= rearm) {
			armed = true;
		} else if (armed && level < limit) {
			armed = false;
			return true;
		}
		return false;
	}
}
