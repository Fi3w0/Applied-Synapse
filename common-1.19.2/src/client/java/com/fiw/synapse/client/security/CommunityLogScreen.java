package com.fiw.synapse.client.security;

import com.mojang.blaze3d.vertex.PoseStack;
import java.time.LocalDate;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.RowList;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.core.security.LogEntry;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.client.gui.implementations.AESubScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.Scrollbar;

/** What was taken and put in at this terminal, and how much of today's limit the player has left. */
public class CommunityLogScreen extends SynapseScreen<CommunityLogMenu> {
	private static final String KEY = "gui.applied_synapse.community_terminal.";

	public CommunityLogScreen(CommunityLogMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
		AESubScreen.addBackButton(menu, "back", widgets);
		Scrollbar bar = widgets.addScrollBar("logScroll", Scrollbar.SMALL);
		widgets.add("log", new RowList<>(LogList.ROW, bar, () -> menu.view.lines(), this::drawLine)
				.tooltip((entry, x, width) -> LogList.details(entry))
				.whenEmpty(() -> Component.translatable("gui.applied_synapse.log.empty")));
	}

	@Override
	protected Component heading() {
		return Component.translatable(KEY + "log");
	}

	@Override
	protected int titleWidth() {
		return imageWidth - 40;
	}

	private void drawLine(GuiGraphics g, LogEntry<AEKey> entry, int x, int y, int width) {
		AePaint.key(g, entry.key(), x + 1, y);
		String when = LogList.when(entry.time(), LocalDate.now());
		int whenX = x + width - 3 - font.width(when);
		g.drawString(font, when, whenX, y + 4, text(), false);
		// The row's tooltip has the whole line.
		int color = entry.state() == LogEntry.CraftState.CANCELLED ? error()
				: entry.action() == LogEntry.Action.INSERT ? AePaint.GOOD : text();
		g.drawString(font, TextFit.cut(font, LogList.line(entry, AmountFormat.SLOT), whenX - x - 24), x + 20, y + 4, color,
				false);
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawFG(poses, offsetX, offsetY, mouseX, mouseY);
		TextFit.box(g, font, limits(menu.view), 8, 23, imageWidth - 16, 18, text());
	}

	private static Component limits(CommunityLogMenu.View view) {
		if (!view.limited()) {
			return Component.translatable(KEY + "no_limit");
		}
		if (view.total() > 0 && view.perItem() > 0) {
			return Component.translatable(KEY + "limit_both", view.taken(), view.total(), view.perItem());
		}
		if (view.total() > 0) {
			return Component.translatable(KEY + "limit_total", view.taken(), view.total());
		}
		return Component.translatable(KEY + "limit_item", view.taken(), view.perItem());
	}
}
