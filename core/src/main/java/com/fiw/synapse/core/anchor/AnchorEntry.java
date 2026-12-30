package com.fiw.synapse.core.anchor;

/** One Spatial Anchor keeping a chunk loaded. */
public record AnchorEntry(int x, int y, int z, String owner, boolean active) {
	public static final String UNKNOWN_OWNER = "Unknown";

	public AnchorEntry {
		if (owner == null || owner.isBlank()) {
			owner = UNKNOWN_OWNER;
		}
	}
}
