package com.fiw.synapse.core.admin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure, dependency-free state and JSON codec for admin feature toggles. Every known
 * {@link FeatureId} defaults to enabled; unknown ids are ignored on read and refused on edit.
 */
public final class FeatureToggles {
	private final Map<String, Boolean> states = new LinkedHashMap<>();
	private volatile boolean anyDisabled;
	private volatile int version;

	public FeatureToggles() {
		resetAllEnabled();
	}

	public synchronized void resetAllEnabled() {
		states.clear();
		for (FeatureId feature : FeatureId.values()) {
			states.put(feature.id(), Boolean.TRUE);
		}
		anyDisabled = false;
		version++;
	}

	/** Goes up on every edit, reset and load. */
	public int version() {
		return version;
	}

	/** Fast check: false when every feature is enabled. */
	public boolean hasAnyDisabled() {
		return anyDisabled;
	}

	public synchronized boolean isEnabled(String featureId) {
		if (featureId == null) {
			return true;
		}
		return states.getOrDefault(featureId, Boolean.TRUE);
	}

	/** Sets a known feature's state; returns false if {@code featureId} is unknown. */
	public synchronized boolean setEnabled(String featureId, boolean enabled) {
		if (!FeatureId.isKnown(featureId)) {
			return false;
		}
		states.put(featureId, enabled);
		recomputeAnyDisabled();
		return true;
	}

	public synchronized Map<String, Boolean> snapshot() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(states));
	}

	public synchronized List<String> disabled() {
		List<String> out = new ArrayList<>();
		for (var entry : states.entrySet()) {
			if (!entry.getValue()) {
				out.add(entry.getKey());
			}
		}
		return List.copyOf(out);
	}

	/** Serializes all toggles as a human-editable flat JSON object. */
	public synchronized String toJson() {
		StringBuilder sb = new StringBuilder();
		sb.append("{\n");
		int i = 0;
		int size = states.size();
		for (var entry : states.entrySet()) {
			sb.append("  \"").append(entry.getKey()).append("\": ").append(entry.getValue());
			if (++i < size) {
				sb.append(',');
			}
			sb.append('\n');
		}
		sb.append("}\n");
		return sb.toString();
	}

	/**
	 * Loads toggles from a flat JSON object of {@code "id": true|false}. Missing known keys stay
	 * enabled. Throws {@link IllegalArgumentException}, changing nothing, when the text is not
	 * such an object: a value that is not {@code true} or {@code false} (a typo such as
	 * {@code False} or {@code "false"}), a repeated key, a missing comma or anything after the
	 * closing brace. An admin's typo must not quietly turn a feature back on.
	 *
	 * @return the keys that are not a known feature id, ignored, in file order
	 */
	public synchronized List<String> loadJson(String json) {
		if (json == null) {
			throw new IllegalArgumentException("JSON text is null");
		}
		Map<String, Boolean> read = new FlatJsonReader(json).read();
		List<String> unknown = new ArrayList<>();
		resetAllEnabled();
		read.forEach((key, value) -> {
			if (FeatureId.isKnown(key)) {
				states.put(key, value);
			} else {
				unknown.add(key);
			}
		});
		recomputeAnyDisabled();
		return List.copyOf(unknown);
	}

	private void recomputeAnyDisabled() {
		version++;
		for (Boolean value : states.values()) {
			if (!value) {
				anyDisabled = true;
				return;
			}
		}
		anyDisabled = false;
	}
}
