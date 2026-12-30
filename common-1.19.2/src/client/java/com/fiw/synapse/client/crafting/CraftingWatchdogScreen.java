package com.fiw.synapse.client.crafting;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.TypedText;
import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.client.ae.TypedNumber;
import com.fiw.synapse.crafting.CraftingWatchdogMenu;
import com.fiw.synapse.tooltip.TimeText;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;

/** The job to watch, the stall time, and the job that waits longest with how long it has waited. */
public class CraftingWatchdogScreen extends SynapseScreen<CraftingWatchdogMenu> {
	private static final String KEY = "gui.applied_synapse.crafting_watchdog.";
	private static final int PANEL_Y = 51;

	private final AETextField seconds;

	public CraftingWatchdogScreen(CraftingWatchdogMenu menu, Inventory inventory, Component title,
			ScreenStyle style) {
		super(menu, inventory, title, style);
		seconds = addText("seconds", Component.translatable(KEY + "seconds"), Component.empty(), 8);
		seconds.setValue(Integer.toString(menu.seconds()));
		seconds.setFilter(TypedNumber::accepts);
		seconds.setResponder(text -> TypedNumber.parseUpTo(text, Integer.MAX_VALUE)
				.ifPresent(value -> menu.setSeconds((int) value)));
		((AppEngSlot) menu.getSlots(SlotSemantics.CONFIG).get(0))
				.setEmptyTooltip(List.of(Component.translatable(KEY + "slot_tip")));
	}

	/** Out of the field, what the watchdog really has: a time over the limit is cut, an empty one not taken. */
	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		String set = Integer.toString(menu.seconds());
		if (!seconds.isFocused() && !seconds.getValue().equals(set)) {
			TypedText.show(seconds, set);
		}
		mark(seconds, TypedNumber.parse(seconds.getValue()).isPresent());
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawFG(poses, offsetX, offsetY, mouseX, mouseY);
		boolean every = menu.getSlots(SlotSemantics.CONFIG).get(0).getItem().isEmpty();
		label(g, Component.translatable(KEY + (every ? "every_job" : "filter")), 30, 18, 138);
		label(g, Component.translatable(KEY + "running", menu.stuck ? 15 : 0, menu.running), 30, 28, 138);
		label(g, Component.translatable(KEY + "seconds"), 8, 39, 116);
		if (menu.job == null) {
			TextFit.box(g, font, menu.offline != null ? menu.offline : Component.translatable(KEY + "idle"), 13,
					PANEL_Y + 14, 150, 8, menu.offline != null ? error() : text());
			return;
		}
		AePaint.slot(g, 11, PANEL_Y + 3);
		AePaint.key(g, menu.job.what(), 12, PANEL_Y + 4);
		TextFit.pair(g, font, menu.job.what().getDisplayName(), TimeText.ofSeconds(menu.waitedSeconds), 32, PANEL_Y + 3, 132,
				text(), menu.stuck ? error() : text());
		AePaint.bar(g, 32, PANEL_Y + 14, 132, 6, menu.waitedSeconds / (float) Math.max(1, menu.seconds()),
				menu.stuck ? error() : AePaint.GOOD);
		label(g, menu.waitingFor == null ? Component.translatable(KEY + "no_push")
				: Component.translatable(KEY + "waiting_for", menu.waitingFor.what().getDisplayName()), 12,
				PANEL_Y + 25, 152);
	}

	@Override
	public void drawBG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY,
			float partialTicks) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawBG(poses, offsetX, offsetY, mouseX, mouseY, partialTicks);
		frames(g, offsetX, offsetY, SlotSemantics.CONFIG);
		AePaint.well(g, offsetX + 8, offsetY + PANEL_Y, 160, 37);
	}
}
