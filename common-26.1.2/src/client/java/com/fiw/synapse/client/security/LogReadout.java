package com.fiw.synapse.client.security;

import java.time.LocalDate;
import java.util.List;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.look.Look;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.core.security.LogLines;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.client.api.AEKeyRendering;

/** Draws a {@link LogList} on the Security Station's readout: who and how much, the item below. */
final class LogReadout {
	private static final String KEY = "gui.applied_synapse.log.";

	private LogReadout() {
	}

	/** Draws in coordinates relative to the window's corner. */
	static void draw(GuiGraphicsExtractor g, Font font, LogList log, int mx, int my) {
		var list = log.list;
		List<LogEntry<AEKey>> shown = log.shown();
		if (shown.isEmpty()) {
			TextFit.box(g, font, Component.translatable(KEY + (log.noMatch() ? "no_match" : "empty")), list.x + 3, list.y + 4, list.width - 6, 18,
					Look.CYAN_DIM);
			return;
		}
		LocalDate today = LocalDate.now();
		int hovered = list.indexAt(mx, my, shown.size());
		for (int i = list.offset(); i < shown.size() && list.visible(i); i++) {
			LogEntry<AEKey> entry = shown.get(i);
			int y = list.rowY(i);
			if (i == hovered) {
				g.fill(list.x, y, list.x + list.width, y + LogList.ROW, Look.HOVER);
			}
			AEKeyRendering.drawInGui(Minecraft.getInstance(), g, list.x + 2, y + 1, entry.key());
			String when = LogList.when(entry.time(), today);
			int right = list.x + list.width - 3;
			int whenX = right - font.width(when);
			g.text(font, when, whenX, y + 1, Look.CYAN_DIM, false);
			int x = list.x + 21;
			// The row's tooltip has the whole line, so a long one is just cut.
			g.text(font, TextFit.cut(font, who(entry), whenX - 4 - x), x, y + 1, color(entry), false);
			g.text(font, TextFit.cut(font, entry.key().getDisplayName(), right - x), x, y + 10, Look.CYAN_MID, false);
		}
		Look.scrollBar(g, list.x + list.width, list.y, list.height(), list.offset(), list.rows, shown.size());
	}

	private static Component who(LogEntry<AEKey> entry) {
		return Component.translatable(KEY + "short." + LogLines.action(entry), entry.playerName(),
				entry.key().formatAmount(entry.amount(), AmountFormat.SLOT));
	}

	private static int color(LogEntry<AEKey> entry) {
		if (entry.state() == LogEntry.CraftState.CANCELLED) {
			return Look.RED;
		}
		return switch (entry.action()) {
			case INSERT -> Look.GREEN;
			case TAKE -> Look.AMBER;
			case CRAFT -> Look.CYAN;
		};
	}
}
