package com.fiw.synapse.core.filter;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * One line of a Rule Filter: what it looks at, its text, and whether a match allows or denies.
 * A rule whose text cannot be read never matches; {@link #error()} says why.
 */
public final class Rule {
	public static final int MAX_TEXT = TagExpression.MAX_LENGTH;

	private final RuleKind kind;
	private final String text;
	private final boolean allow;
	private final Predicate<KeyFacts> test;
	private final RuleSyntaxException error;

	private Rule(RuleKind kind, String text, boolean allow, Predicate<KeyFacts> test,
			RuleSyntaxException error) {
		this.kind = kind;
		this.text = text;
		this.allow = allow;
		this.test = test;
		this.error = error;
	}

	/** Builds a rule. The text is cleaned the way it is saved; a bad text gives a rule that never matches. */
	public static Rule of(RuleKind kind, String text, boolean allow) {
		String raw = text == null ? "" : text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
		String clean = kind == RuleKind.TAG ? raw.trim() : TagIds.clean(raw);
		if (clean.length() > MAX_TEXT) {
			// Some letters get longer in lower case, and a longer text does not fit its packet.
			clean = clean.substring(0, MAX_TEXT);
		}
		try {
			return new Rule(kind, clean, allow, compile(kind, clean), null);
		} catch (RuleSyntaxException e) {
			return new Rule(kind, clean, allow, facts -> false, e);
		}
	}

	private static Predicate<KeyFacts> compile(RuleKind kind, String text) throws RuleSyntaxException {
		if (kind.needsArgument() && text.isEmpty()) {
			throw new RuleSyntaxException(RuleSyntaxException.Reason.EMPTY, 0);
		}
		return switch (kind) {
			case TAG -> TagExpression.parse(text)::matches;
			case MOD -> {
				TagIds.validateModId(text);
				yield facts -> facts.modId().equals(text);
			}
			case ITEM -> {
				String id = TagIds.validateId(text, 0, false);
				yield facts -> facts.id().equals(id);
			}
			case ENCHANTED -> KeyFacts::enchanted;
			case DAMAGED -> KeyFacts::damaged;
			case UNSTACKABLE -> KeyFacts::unstackable;
			case COMPONENT -> {
				if (text.isEmpty()) {
					yield KeyFacts::hasChangedComponents;
				}
				String id = TagIds.validateId(text, 0, false);
				yield facts -> facts.hasChangedComponent(id);
			}
			case POTION -> KeyFacts::potion;
		};
	}

	public boolean matches(KeyFacts facts) {
		return test.test(facts);
	}

	public RuleKind kind() {
		return kind;
	}

	public String text() {
		return text;
	}

	public boolean allow() {
		return allow;
	}

	/** Why the text cannot be read, or null when it can. */
	public RuleSyntaxException error() {
		return error;
	}

	public Rule withAllow(boolean value) {
		return value == allow ? this : new Rule(kind, text, value, test, error);
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof Rule rule && rule.kind == kind && rule.allow == allow && rule.text.equals(text);
	}

	@Override
	public int hashCode() {
		return Objects.hash(kind, text, allow);
	}

	@Override
	public String toString() {
		return (allow ? "allow " : "deny ") + kind.id() + (text.isEmpty() ? "" : " " + text);
	}
}
