package com.fiw.synapse.client.ring;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import com.fiw.synapse.client.compat.Tooltips;
import com.fiw.synapse.client.look.HotSpot;
import com.fiw.synapse.core.ring.FeedMode;
import com.fiw.synapse.ring.feed.FeedMenu;
import com.fiw.synapse.ring.feed.FeedPayload;
import com.fiw.synapse.ring.feed.FeedPayload.Choice;
import com.fiw.synapse.ring.feed.FeedSettings;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.client.gui.implementations.AESubScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.SlotSemantics;

/** The food page of an Auto-feed Card: three modes, the list of foods and the protection of expensive food. */
public final class FeedScreen extends SynapseScreen<FeedMenu> {
	private static final String KEY = "gui.applied_synapse.auto_feed.";

	private final List<HotSpot> modes = new ArrayList<>();
	private final Button list;
	private final Button protect;

	public FeedScreen(FeedMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
		if (menu.inMachine()) {
			AESubScreen.addBackButton(menu, "back", widgets);
		}
		for (FeedMode mode : FeedMode.values()) {
			HotSpot row = new HotSpot(0, 0, 0, 0, name(mode), () -> choose(Choice.of(mode)),
					(g, spot, lit) -> paint(g, spot, mode, lit));
			Tooltips.set(row, Tooltip.create(Component.translatable(KEY + "mode." + mode.id() + ".tip")));
			widgets.add("mode_" + mode.id(), row);
			modes.add(row);
		}
		list = addAction("list", Component.empty(),
				() -> choose(menu.settings().onlyListed() ? Choice.NEVER_LISTED : Choice.ONLY_LISTED));
		protect = addAction("protect", Component.empty(),
				() -> choose(menu.settings().protect() ? Choice.DO_NOT_PROTECT : Choice.PROTECT));
	}

	private void choose(Choice choice) {
		send(new FeedPayload(menu.containerId, choice));
	}

	static Component name(FeedMode mode) {
		return Component.translatable(KEY + "mode." + mode.id());
	}

	/** The food that stands for a mode. */
	static ItemStack icon(FeedMode mode) {
		return new ItemStack(switch (mode) {
			case AUTO -> Items.BREAD;
			case FULL -> Items.COOKED_BEEF;
			case SMART -> Items.GOLDEN_CARROT;
		});
	}

	private void paint(GuiGraphics g, HotSpot row, FeedMode mode, boolean lit) {
		AePaint.row(g, row.x, row.y, row.getWidth(), row.getHeight(), menu.settings().mode() == mode, lit);
		g.renderItem(icon(mode), row.x + 1, row.y);
		TextFit.box(g, font, row.getMessage(), row.x + 21, row.y + 4, row.getWidth() - 24, 8, text());
	}

	@Override
	protected int titleWidth() {
		return menu.inMachine() ? 142 : super.titleWidth();
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		FeedSettings settings = menu.settings();
		show(list, settings.onlyListed() ? "only_listed" : "never_listed");
		show(protect, settings.protect() ? "protect_on" : "protect_off");
		// The list alone decides then.
		protect.active = !settings.onlyListed();
	}

	private static void show(Button button, String key) {
		Component label = Component.translatable(KEY + key);
		if (!label.equals(button.getMessage())) {
			button.setMessage(label);
			Tooltips.set(button, Tooltip.create(Component.translatable(KEY + key + ".tip")));
		}
	}

	@Override
	public void drawBG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY, float partialTicks) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawBG(poses, offsetX, offsetY, mouseX, mouseY, partialTicks);
		frames(g, offsetX, offsetY, SlotSemantics.CONFIG);
	}
}
