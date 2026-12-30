package com.fiw.synapse.core.filter;

import java.util.Collection;

/**
 * What the rules may ask about one item or fluid. The game side answers; ids are full
 * {@code namespace:path} strings.
 */
public interface KeyFacts {
	/** The item or fluid id. */
	String id();

	/** The namespace of the id. */
	default String modId() {
		int colon = id().indexOf(':');
		return colon < 0 ? "minecraft" : id().substring(0, colon);
	}

	boolean hasTag(String tag);

	/** Every tag, for wildcard matches. */
	Collection<String> tags();

	boolean enchanted();

	boolean damaged();

	boolean unstackable();

	/** True when the key carries data that differs from its defaults. */
	boolean hasChangedComponents();

	/** True when the key carries the component with this id, changed from its default. */
	boolean hasChangedComponent(String component);

	boolean potion();
}
