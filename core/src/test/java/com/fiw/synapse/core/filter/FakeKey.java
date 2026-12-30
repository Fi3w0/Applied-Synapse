package com.fiw.synapse.core.filter;

import java.util.Set;

/** A hand-made item for the rule tests. */
record FakeKey(String id, Set<String> tags, boolean enchanted, boolean damaged, boolean unstackable,
		Set<String> components, boolean potion) implements KeyFacts {

	static FakeKey item(String id, String... tags) {
		return new FakeKey(id, Set.of(tags), false, false, false, Set.of(), false);
	}

	FakeKey asEnchanted() {
		return new FakeKey(id, tags, true, damaged, unstackable, components, potion);
	}

	FakeKey asDamaged() {
		return new FakeKey(id, tags, enchanted, true, true, components, potion);
	}

	FakeKey withComponent(String component) {
		return new FakeKey(id, tags, enchanted, damaged, unstackable, Set.of(component), potion);
	}

	FakeKey asPotion() {
		return new FakeKey(id, tags, enchanted, damaged, true, components, true);
	}

	@Override
	public boolean hasTag(String tag) {
		return tags.contains(tag);
	}

	@Override
	public boolean hasChangedComponents() {
		return !components.isEmpty();
	}

	@Override
	public boolean hasChangedComponent(String component) {
		return components.contains(component);
	}
}
