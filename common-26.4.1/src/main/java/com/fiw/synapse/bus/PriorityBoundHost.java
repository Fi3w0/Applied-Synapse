package com.fiw.synapse.bus;

import appeng.helpers.IPriorityHost;

/**
 * A Rule bus with a priority bound (the Import and Export Buses). The
 * bound is the bus's {@link IPriorityHost} number; it only applies while on.
 */
public interface PriorityBoundHost extends IPriorityHost {
	boolean boundEnabled();

	void setBoundEnabled(boolean enabled);

	/** True for the import bus: it inserts only at or above the bound. False: extracts at or below. */
	boolean boundIsMinimum();
}
