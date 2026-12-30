package com.fiw.synapse.core;

/**
 * Which entries of a long list one look covers. A list longer than the limit is gone through in turns:
 * each look starts where the last one stopped and wraps around at the end.
 */
public final class ScanWindow {
	private int size;
	private int limit;
	private int start;
	private int next;

	/** Starts the next look, at a list that has {@code size} entries now. */
	public void move(int size, int limit) {
		this.size = size;
		this.limit = limit;
		start = rotates() ? next % size : 0;
		next = rotates() ? (start + limit) % size : 0;
	}

	/** Whether the list has more entries than one look covers. */
	public boolean rotates() {
		return size > limit;
	}

	/** The index of the n-th entry this look covers, counted from where it starts. */
	public int entry(int n) {
		return (start + n) % size;
	}

	public boolean covers(int index) {
		return !rotates() || Math.floorMod(index - start, size) < limit;
	}

	/** True when neither this entry nor any after it is covered, so a walk over the list can end. */
	public boolean endsBefore(int index) {
		return rotates() && start + limit <= size && index >= start + limit;
	}
}
