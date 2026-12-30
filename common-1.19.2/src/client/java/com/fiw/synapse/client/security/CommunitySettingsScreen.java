package com.fiw.synapse.client.security;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;

import com.fiw.synapse.client.ae.AmountField;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.community.CommunitySettingsMenu;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import appeng.client.gui.implementations.AESubScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;

/** The 36 public items and the two daily limits of a Community Terminal. */
public class CommunitySettingsScreen extends SynapseScreen<CommunitySettingsMenu> {
	private static final String KEY = "gui.applied_synapse.community_terminal.";

	private final AmountField perItem;
	private final AmountField total;

	public CommunitySettingsScreen(CommunitySettingsMenu menu, Inventory inventory, Component title,
			ScreenStyle style) {
		super(menu, inventory, title, style);
		AESubScreen.addBackButton(menu, "back", widgets);
		perItem = addAmount("perItem", Component.translatable(KEY + "per_item"), menu::setPerItem)
				.emptyWhenZero(Component.translatable(KEY + "off"));
		perItem.show((int) menu.perItem());
		total = addAmount("total", Component.translatable(KEY + "total"), menu::setTotal)
				.emptyWhenZero(Component.translatable(KEY + "off"));
		total.show((int) menu.total());
		for (Slot slot : menu.getSlots(SlotSemantics.CONFIG)) {
			((AppEngSlot) slot).setEmptyTooltip(List.of(Component.translatable(KEY + "slot_tip")));
		}
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		perItem.sync((int) menu.perItem());
		total.sync((int) menu.total());
	}

	@Override
	protected Component heading() {
		return Component.translatable(KEY + "settings");
	}

	@Override
	protected int titleWidth() {
		return 142;
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawFG(poses, offsetX, offsetY, mouseX, mouseY);
		label(g, Component.translatable(KEY + "per_item"), 8, 99, 101);
		label(g, Component.translatable(KEY + "total"), 8, 114, 101);
	}

	@Override
	public void onClose() {
		perItem.commit();
		total.commit();
		super.onClose();
	}

	@Override
	public void drawBG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY,
			float partialTicks) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawBG(poses, offsetX, offsetY, mouseX, mouseY, partialTicks);
		frames(g, offsetX, offsetY, SlotSemantics.CONFIG);
	}
}
