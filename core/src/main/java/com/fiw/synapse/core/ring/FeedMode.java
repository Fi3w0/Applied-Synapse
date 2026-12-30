package com.fiw.synapse.core.ring;

import java.util.Locale;

/** When the Auto-feed card eats, and what it likes best. See {@link FoodPick}. */
public enum FeedMode {
	/** Eats when the food level falls to the server's limit, the biggest food that fits. */
	AUTO,
	/** Eats as soon as something fits, so that the player keeps healing. */
	FULL,
	/** Waits for the food that lasts longest, and eats earlier when hurt. */
	SMART;

	/** The name it is saved under. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** The mode of that name, or {@code fallback} for one this version does not know. */
	public static FeedMode byId(String id, FeedMode fallback) {
		for (FeedMode mode : values()) {
			if (mode.id().equals(id)) {
				return mode;
			}
		}
		return fallback;
	}
}
