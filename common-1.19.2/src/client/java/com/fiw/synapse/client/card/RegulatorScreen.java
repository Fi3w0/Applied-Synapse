package com.fiw.synapse.client.card;

import com.mojang.blaze3d.vertex.PoseStack;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.card.RegulatorMenu;
import com.fiw.synapse.card.RegulatorPayload;
import com.fiw.synapse.client.ae.SynapseScreen;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.client.gui.NumberEntryType;
import appeng.client.gui.implementations.AESubScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.NumberEntryWidget;

/** Sets N on a Regulator Card with AE2's number entry, like the level of a Level Emitter. */
public final class RegulatorScreen extends SynapseScreen<RegulatorMenu> {
	private final NumberEntryWidget limit;
	/** The number last shown or sent, or -1 while the card has not reached the client yet. */
	private int shown = -1;
	/** What the card had last, to notice when another player at the same machine changes it. */
	private int onCard = -1;

	public RegulatorScreen(RegulatorMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
		if (menu.inMachine()) {
			AESubScreen.addBackButton(menu, "back", widgets);
		}
		limit = widgets.addNumberEntryWidget("limit", NumberEntryType.UNITLESS);
		limit.setTextFieldStyle(style.getWidget("limitInput"));
		limit.setMinValue(0);
		limit.setMaxValue(RegulatorCardItem.MAX_LIMIT);
		limit.setOnChange(() -> {
			if (!menu.inMachine()) {
				apply();
			}
		});
		limit.setOnConfirm(this::onClose);
	}

	@Override
	protected int titleWidth() {
		return menu.inMachine() ? 142 : super.titleWidth();
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		if (menu.held().isEmpty() || menu.limit() == onCard) {
			return;
		}
		onCard = menu.limit();
		// A held card has one player, and what comes back of their own typing must not undo the next key.
		if (shown < 0 || menu.inMachine() && !editing()) {
			shown = onCard;
			limit.setLongValue(shown);
		}
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawFG(poses, offsetX, offsetY, mouseX, mouseY);
		label(g, Component.translatable("gui.applied_synapse.regulator.limit"), 8, 81, 160);
	}

	/** Whether the field holds something other than the number last shown or sent. */
	private boolean editing() {
		return limit.getIntValue().orElse(-1) != shown;
	}

	private void apply() {
		limit.getIntValue().ifPresent(value -> {
			if (shown >= 0 && value != shown) {
				shown = value;
				send(new RegulatorPayload(menu.containerId, value));
			}
		});
	}

	/**
	 * In a working bus a number counts only once it is whole: the "5" on the way to "5000" would
	 * already move items. The next click, such as the one on the way back, or closing applies it.
	 */
	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		apply();
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public void onClose() {
		apply();
		super.onClose();
	}
}
