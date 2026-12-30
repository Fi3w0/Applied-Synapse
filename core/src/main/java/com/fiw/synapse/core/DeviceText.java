package com.fiw.synapse.core;

import java.util.Locale;

/** The names players give to devices, and the search box over a list of devices. */
public final class DeviceText {
	public static final int MAX_NAME_LENGTH = 64;

	private DeviceText() {
	}

	/** A typed name without spaces around it and cut to {@link #MAX_NAME_LENGTH}. Blank means no name. */
	public static String cleanName(String raw) {
		String name = raw == null ? "" : raw.strip();
		return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
	}

	/** True when any of the texts holds what was typed, whatever its case. An empty box finds everything. */
	public static boolean matches(String query, String... texts) {
		String needle = query.strip().toLowerCase(Locale.ROOT);
		for (String text : texts) {
			if (text.toLowerCase(Locale.ROOT).contains(needle)) {
				return true;
			}
		}
		return needle.isEmpty();
	}
}
