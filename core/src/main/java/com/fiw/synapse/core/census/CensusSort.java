package com.fiw.synapse.core.census;

import java.util.Comparator;

/** Sort orders supported by the network census command. */
public enum CensusSort {
	SIZE("size", Comparator.comparingInt(NetworkEntry::nodes).reversed()),
	TYPES("types", Comparator.comparingInt(NetworkEntry::itemTypes).reversed()),
	CPUS("cpus", Comparator.comparingInt(NetworkEntry::cpus).reversed()
			.thenComparing(Comparator.comparingInt(NetworkEntry::busyCpus).reversed())),
	BUSY("busy", Comparator.comparingLong(NetworkEntry::totalAvgNanos).reversed()
			.thenComparing(Comparator.comparingDouble(NetworkEntry::busyScore).reversed())
			.thenComparing(Comparator.comparingInt(NetworkEntry::awakeDevices).reversed()));

	private final String key;
	private final Comparator<NetworkEntry> primary;

	CensusSort(String key, Comparator<NetworkEntry> primary) {
		this.key = key;
		this.primary = primary;
	}

	public String key() {
		return key;
	}

	public Comparator<NetworkEntry> comparator() {
		return primary
				.thenComparing(Comparator.comparingInt(NetworkEntry::nodes).reversed())
				.thenComparingInt(NetworkEntry::serial);
	}
}
