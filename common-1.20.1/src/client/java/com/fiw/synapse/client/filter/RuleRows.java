package com.fiw.synapse.client.filter;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.AePaint;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.filter.RuleSyntaxException;
import com.fiw.synapse.filter.RuleFilterPayload.Op;
import com.fiw.synapse.filter.RuleText;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import appeng.client.gui.Icon;

/** One line of the rule list: the allow or deny mark, the rule, and up, down and remove. */
final class RuleRows {
	static final int HEIGHT = 12;
	private static final String KEY = "gui.applied_synapse.rule_filter.";
	private static final int MARK = 10;

	/** A rule with its place in the filter, which the edits name. */
	record Row(int index, Rule rule, boolean last, @Nullable Component unknown) {
		boolean fine() {
			return rule.error() == null && unknown == null;
		}
	}

	private RuleRows() {
	}

	static List<Row> of(List<Rule> rules) {
		List<Row> rows = new ArrayList<>(rules.size());
		for (int i = 0; i < rules.size(); i++) {
			rows.add(new Row(i, rules.get(i), i == rules.size() - 1, RuleCheck.unknown(rules.get(i))));
		}
		return rows;
	}

	static void draw(GuiGraphics g, Row row, int x, int y, int width, int text, int error) {
		AePaint.smallIcon(g, row.rule().allow() ? Icon.SUBSTITUTION_ENABLED : Icon.SUBSTITUTION_DISABLED, x + 2, y + 2);
		var font = Minecraft.getInstance().font;
		int marks = width - 3 * MARK - 1;
		// The row's tooltip has the whole rule.
		g.drawString(font, TextFit.cut(font, name(row.rule(), marks - 14), marks - 14), x + 13, y + 2,
				row.fine() ? text : error, false);
		if (row.index() > 0) {
			AePaint.smallIcon(g, Icon.ARROW_UP, x + marks + 1, y + 2);
		}
		if (!row.last()) {
			AePaint.smallIcon(g, Icon.ARROW_DOWN, x + marks + MARK + 1, y + 2);
		}
		AePaint.smallIcon(g, Icon.CLEAR, x + marks + 2 * MARK + 1, y + 2);
	}

	/**
	 * Tags that do not fit lose "minecraft:", which the game takes as read, and then the middle: what tells
	 * #forge:storage_blocks/iron from #forge:storage_blocks/gold is at the end.
	 */
	static Component tag(String tag, int width) {
		var font = Minecraft.getInstance().font;
		String shown = font.width(tag) <= width ? tag : tag.replace("#minecraft:", "#");
		if (font.width(shown) <= width || shown.indexOf(' ') >= 0) {
			return Component.literal(shown);
		}
		String start = shown.substring(0, Math.max(1, shown.indexOf(':') + 1)) + "\u2026";
		return Component.literal(start + font.plainSubstrByWidth(shown, width - font.width(start), true));
	}

	/** Short enough to tell rows apart: a tag has its own sign, and an item its name. */
	private static Component name(Rule rule, int width) {
		if (rule.error() != null) {
			return RuleText.body(rule);
		}
		if (rule.kind() == RuleKind.TAG) {
			return tag(rule.text(), width);
		}
		ResourceLocation id = rule.kind() == RuleKind.ITEM ? ResourceLocation.tryParse(rule.text()) : null;
		return id != null && BuiltInRegistries.ITEM.containsKey(id)
				? new ItemStack(BuiltInRegistries.ITEM.get(id)).getHoverName()
				: RuleText.body(rule);
	}

	/** What a click at {@code x} does, or null where there is nothing to press. */
	static Op action(int x, int width) {
		if (x < 12) {
			return Op.TOGGLE;
		}
		int marks = width - 3 * MARK - 1;
		return x < marks ? null : new Op[] { Op.UP, Op.DOWN, Op.REMOVE }[Math.min(2, (x - marks) / MARK)];
	}

	static List<Component> tooltip(Row row, int x) {
		if (x < 12) {
			return List.of(Component.translatable(KEY + "toggle_tip"));
		}
		Component line = RuleText.line(row.rule());
		return row.fine() ? List.of(line)
				: List.of(line, row.unknown() != null ? row.unknown() : why(row.rule().error()));
	}

	/** Why a rule cannot be read, and at which of its characters, counted from one. */
	private static Component why(RuleSyntaxException error) {
		return Component.translatable(KEY + "error",
				Component.translatable(KEY + "error." + error.reason().id(), error.detail()), error.position() + 1);
	}
}
