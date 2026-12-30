package com.fiw.synapse.filter;

import com.fiw.synapse.core.filter.Rule;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** How a rule reads in tooltips and on the screen, for example "Allow: tag #forge:armors". */
public final class RuleText {
	private static final int SHORT = 40;

	private RuleText() {
	}

	public static MutableComponent line(Rule rule) {
		return line(rule, rule.text());
	}

	/** The same with a long text cut, for tooltips: 256 characters are ten lines in a small window. */
	public static MutableComponent shortLine(Rule rule) {
		String text = rule.text();
		return line(rule, text.codePointCount(0, text.length()) <= SHORT ? text
				: text.substring(0, text.offsetByCodePoints(0, SHORT)) + "\u2026");
	}

	private static MutableComponent line(Rule rule, String text) {
		MutableComponent verb = Component.translatable(rule.allow() ? "gui.applied_synapse.rule_filter.allow"
				: "gui.applied_synapse.rule_filter.deny")
				.withStyle(rule.allow() ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_RED);
		return verb.append(" ").append(body(rule, text));
	}

	/** The rule without its allow or deny word. */
	public static MutableComponent body(Rule rule) {
		return body(rule, rule.text());
	}

	private static MutableComponent body(Rule rule, String text) {
		MutableComponent kind = Component.translatable("gui.applied_synapse.rule_filter.kind." + rule.kind().id());
		if (text.isEmpty()) {
			return kind;
		}
		return kind.append(" " + text);
	}
}
