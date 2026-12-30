package com.fiw.synapse.core.filter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The ordered rules of one Rule Filter. Rules are checked top to bottom and the first match
 * decides. With no match the key is denied, or allowed when {@link #invert()} is on.
 * Instances never change; the edit methods return a new filter.
 */
public final class RuleFilter {
	public static final int MAX_RULES = 16;
	public static final RuleFilter EMPTY = new RuleFilter(List.of(), false);

	private final List<Rule> rules;
	private final boolean invert;

	public RuleFilter(List<Rule> rules, boolean invert) {
		this.rules = List.copyOf(rules.size() > MAX_RULES ? rules.subList(0, MAX_RULES) : rules);
		this.invert = invert;
	}

	public List<Rule> rules() {
		return rules;
	}

	public boolean invert() {
		return invert;
	}

	public boolean allows(KeyFacts facts) {
		for (Rule rule : rules) {
			if (rule.matches(facts)) {
				return rule.allow();
			}
		}
		return invert;
	}

	public boolean isFull() {
		return rules.size() >= MAX_RULES;
	}

	/** True when a rule for the same things is on the list, whether it allows or denies them. */
	public boolean has(Rule rule) {
		return rules.contains(rule) || rules.contains(rule.withAllow(!rule.allow()));
	}

	/** Where a rule seen on {@code row} is now, as others may have moved it; -1 when it is gone or changed. */
	public int find(int row, Rule seen) {
		return inRange(row) && rules.get(row).equals(seen) ? row : rules.indexOf(seen);
	}

	/** Adds a rule at the bottom. A full filter or a repeated rule leaves it unchanged. */
	public RuleFilter add(Rule rule) {
		if (isFull() || has(rule)) {
			return this;
		}
		List<Rule> next = new ArrayList<>(rules);
		next.add(rule);
		return new RuleFilter(next, invert);
	}

	public RuleFilter remove(int index) {
		if (!inRange(index)) {
			return this;
		}
		List<Rule> next = new ArrayList<>(rules);
		next.remove(index);
		return new RuleFilter(next, invert);
	}

	/** Moves a rule one place up (negative step) or down (positive step). */
	public RuleFilter move(int index, int step) {
		int target = index + Integer.signum(step);
		if (!inRange(index) || !inRange(target)) {
			return this;
		}
		List<Rule> next = new ArrayList<>(rules);
		next.set(target, rules.get(index));
		next.set(index, rules.get(target));
		return new RuleFilter(next, invert);
	}

	public RuleFilter toggleAllow(int index) {
		if (!inRange(index)) {
			return this;
		}
		List<Rule> next = new ArrayList<>(rules);
		next.set(index, rules.get(index).withAllow(!rules.get(index).allow()));
		return new RuleFilter(next, invert);
	}

	public RuleFilter withInvert(boolean value) {
		return value == invert ? this : new RuleFilter(rules, value);
	}

	private boolean inRange(int index) {
		return index >= 0 && index < rules.size();
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof RuleFilter filter && filter.invert == invert && filter.rules.equals(rules);
	}

	@Override
	public int hashCode() {
		return Objects.hash(rules, invert);
	}

	@Override
	public String toString() {
		return "RuleFilter" + rules + (invert ? " else allow" : " else deny");
	}
}
