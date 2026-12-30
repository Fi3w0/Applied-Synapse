package com.fiw.synapse.core.filter;

import java.util.Locale;
import java.util.Optional;

/** What a rule looks at. The kinds with an argument read it from the rule's text. */
public enum RuleKind {
	/** A tag expression, for example {@code #c:armors & !#c:armors/horse}. */
	TAG(true),
	/** A mod id, for example {@code minecraft}. */
	MOD(true),
	/** One item or fluid id, for example {@code minecraft:netherite_helmet}. */
	ITEM(true),
	/** Has enchantments, or stores them like an enchanted book. */
	ENCHANTED(false),
	/** Has lost durability. */
	DAMAGED(false),
	/** Stacks to one. */
	UNSTACKABLE(false),
	/** Has data beyond its defaults: any (empty text) or the named component. */
	COMPONENT(false),
	/** Has potion contents: potions, splash and lingering potions, tipped arrows. */
	POTION(false);

	private final boolean needsArgument;

	RuleKind(boolean needsArgument) {
		this.needsArgument = needsArgument;
	}

	/** True when an empty text makes the rule meaningless. */
	public boolean needsArgument() {
		return needsArgument;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static Optional<RuleKind> byId(String id) {
		for (RuleKind kind : values()) {
			if (kind.id().equals(id)) {
				return Optional.of(kind);
			}
		}
		return Optional.empty();
	}
}
