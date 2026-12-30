package com.fiw.synapse.core.anchor;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Result of checking whether a chunk is kept loaded by any ME Spatial Anchor. */
public record AnchorReport(int chunkX, int chunkZ, List<AnchorEntry> anchors) {
	private static final Comparator<AnchorEntry> ORDER = Comparator
			.comparing(AnchorEntry::active).reversed()
			.thenComparing(entry -> AnchorEntry.UNKNOWN_OWNER.equals(entry.owner()))
			.thenComparing(AnchorEntry::owner, String.CASE_INSENSITIVE_ORDER)
			.thenComparingInt(AnchorEntry::x)
			.thenComparingInt(AnchorEntry::y)
			.thenComparingInt(AnchorEntry::z);

	public AnchorReport {
		anchors = List.copyOf(anchors);
	}

	/** Deduplicates anchors by block position and orders them deterministically. */
	public static AnchorReport of(int chunkX, int chunkZ, List<AnchorEntry> raw) {
		Map<String, AnchorEntry> unique = new LinkedHashMap<>();
		for (AnchorEntry entry : raw) {
			String key = entry.x() + "," + entry.y() + "," + entry.z();
			AnchorEntry existing = unique.get(key);
			if (existing == null || (!existing.active() && entry.active())) {
				unique.put(key, entry);
			}
		}
		List<AnchorEntry> sorted = unique.values().stream()
				.sorted(ORDER)
				.toList();
		return new AnchorReport(chunkX, chunkZ, sorted);
	}

	public boolean isLoaded() {
		return !anchors.isEmpty();
	}
}
