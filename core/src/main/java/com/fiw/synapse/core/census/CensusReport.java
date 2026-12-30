package com.fiw.synapse.core.census;

import java.util.List;
import java.util.stream.Collectors;

/** Sorted, bounded network census across the whole server. */
public record CensusReport(
		CensusSort sort,
		boolean timingEnabled,
		int totalNetworks,
		int totalNodes,
		int totalItemTypes,
		int totalCpus,
		int totalBusyCpus,
		List<NetworkEntry> entries) {
	public static final int DEFAULT_LIMIT = 10;
	public static final int MAX_LIMIT = 100;

	public CensusReport {
		entries = List.copyOf(entries);
	}

	public static CensusReport build(List<NetworkEntry> all, CensusSort sort, int limit, boolean timingEnabled) {
		int clamped = Math.max(1, Math.min(limit, MAX_LIMIT));
		int totalNodes = 0;
		int totalTypes = 0;
		int totalCpus = 0;
		int totalBusyCpus = 0;
		for (NetworkEntry entry : all) {
			totalNodes += entry.nodes();
			totalTypes += entry.itemTypes();
			totalCpus += entry.cpus();
			totalBusyCpus += entry.busyCpus();
		}
		List<NetworkEntry> shown = all.stream()
				.sorted(sort.comparator())
				.limit(clamped)
				.toList();
		return new CensusReport(sort, timingEnabled, all.size(), totalNodes, totalTypes,
				totalCpus, totalBusyCpus, shown);
	}

	public static String formatBusiest(List<DeviceLoad> devices, boolean timingEnabled) {
		if (devices.isEmpty()) {
			return "none awake";
		}
		return devices.stream()
				.map(device -> device.format(timingEnabled))
				.collect(Collectors.joining(", "));
	}
}
