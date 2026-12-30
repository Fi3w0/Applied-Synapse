package com.fiw.synapse.core.census;

import java.util.List;

/** Census snapshot of one ME network. */
public record NetworkEntry(
		int serial,
		String owner,
		String dimension,
		int x,
		int y,
		int z,
		int nodes,
		int chunks,
		int itemTypes,
		int cpus,
		int busyCpus,
		int awakeDevices,
		long totalAvgNanos,
		double busyScore,
		List<DeviceLoad> busiestDevices) {
	public static final String UNKNOWN_OWNER = "unowned";
	public static final int MAX_BUSIEST_DEVICES = 3;

	public NetworkEntry {
		if (owner == null || owner.isBlank()) {
			owner = UNKNOWN_OWNER;
		}
		if (dimension == null || dimension.isBlank()) {
			dimension = "unknown";
		}
		busiestDevices = List.copyOf(busiestDevices);
	}

	/** Builds an entry from raw per-device load aggregates, keeping the top busiest kinds. */
	public static NetworkEntry of(
			int serial,
			String owner,
			String dimension,
			int x,
			int y,
			int z,
			int nodes,
			int chunks,
			int itemTypes,
			int cpus,
			int busyCpus,
			List<DeviceLoad> allDevices) {
		int awake = 0;
		long nanos = 0;
		double score = 0.0;
		for (DeviceLoad device : allDevices) {
			awake += device.awakeCount();
			nanos += device.avgNanos();
			score += device.busyScore();
		}
		List<DeviceLoad> top = allDevices.stream()
				.filter(DeviceLoad::isBusy)
				.sorted(DeviceLoad.BUSIEST_FIRST)
				.limit(MAX_BUSIEST_DEVICES)
				.toList();
		return new NetworkEntry(serial, owner, dimension, x, y, z, nodes, chunks, itemTypes,
				cpus, busyCpus, awake, nanos, score, top);
	}
}
