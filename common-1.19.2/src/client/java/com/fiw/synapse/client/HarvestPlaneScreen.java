package com.fiw.synapse.client;

import java.util.ArrayList;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;

import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.client.ae.UpgradeSlots;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import appeng.client.gui.style.ScreenStyle;
import appeng.core.definitions.AEItems;
import appeng.core.localization.ButtonToolTips;

/** What the plane does with the modules and cards in its upgrade panel, one line for each kind. */
public final class HarvestPlaneScreen extends SynapseScreen<HarvestPlaneMenu> {
	/** Read by AE2's style loader, which only looks in the ae2 namespace. */
	public static final String STYLE = "/screens/applied_synapse/harvesting_plane.json";
	private static final String KEY = "gui.applied_synapse.harvesting_plane.";
	private static final int LINES_Y = 18;
	private static final int LINE = 18;

	public HarvestPlaneScreen(HarvestPlaneMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
		UpgradeSlots.add(widgets, menu, style);
	}

	private int installed(ItemLike card) {
		return menu.getUpgrades().getInstalledUpgrades(card);
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawFG(poses, offsetX, offsetY, mouseX, mouseY);
		int trees = installed(FarmingContent.treeFellerModule.get());
		int crops = installed(FarmingContent.cropHarvesterModule.get());
		line(g, 0, FarmingContent.treeFellerModule.get(), trees, Component.translatable(KEY + "trees"));
		line(g, 1, FarmingContent.cropHarvesterModule.get(), crops, Component.translatable(KEY + "crops"));
		int replant = installed(FarmingContent.replantModule.get());
		line(g, 2, FarmingContent.replantModule.get(), replant,
				Component.translatable(KEY + "replant"));
		int range = installed(FarmingContent.rangeCard.get());
		int side = 2 * FarmingContent.settings.get().radius(range) + 1;
		line(g, 3, FarmingContent.rangeCard.get(), range, Component.translatable(KEY + "range", side, side, range));
		int speed = installed(AEItems.SPEED_CARD);
		line(g, 4, AEItems.SPEED_CARD, speed, Component.translatable(KEY + "speed", speed + 1));
		if (menu.trouble != null) {
			state(g, menu.trouble, error());
		} else if (replant > 0 && crops == 0) {
			state(g, Component.translatable(KEY + "replant_alone"), error());
		} else if (trees + crops == 0) {
			state(g, Component.translatable("tooltip.applied_synapse.plane.no_module"), error());
		} else if (menu.findsNothing) {
			state(g, Component.translatable(KEY + "nothing_ripe"), muted());
		}
	}

	private void state(GuiGraphics g, Component state, int color) {
		TextFit.box(g, font, state, 8, 110, 160, 8, color);
	}

	/** The icon and text of a line say which card it is, so a new player knows what to craft. */
	@Override
	protected void renderTooltip(PoseStack poses, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.renderTooltip(poses, mouseX, mouseY);
		int x = mouseX - leftPos;
		int y = mouseY - topPos - LINES_Y;
		if (x < 8 || x >= 168 || y < 0 || !menu.getCarried().isEmpty()) {
			return;
		}
		List<ItemLike> cards = List.of(FarmingContent.treeFellerModule.get(), FarmingContent.cropHarvesterModule.get(),
				FarmingContent.replantModule.get(), FarmingContent.rangeCard.get(), AEItems.SPEED_CARD);
		if (y / LINE < cards.size()) {
			g.renderComponentTooltip(font, tip(new ItemStack(cards.get(y / LINE))), mouseX, mouseY);
		}
	}

	/**
	 * A card's tooltip up to the list of machines that take it. The player has this one open, and with add-ons
	 * the Acceleration Card's list is taller than the window.
	 */
	private List<Component> tip(ItemStack card) {
		List<Component> lines = new ArrayList<>(getTooltipFromItem(card));
		int machines = lines.indexOf(ButtonToolTips.SupportedBy.text());
		return machines < 0 ? lines : lines.subList(0, machines);
	}

	private void line(GuiGraphics g, int line, ItemLike card, int installed, Component effect) {
		int y = LINES_Y + line * LINE;
		AePaint.card(g, card, 8, y, installed > 0);
		TextFit.box(g, font, effect, 30, y + 5, 138, 8, installed == 0 ? muted() : text());
	}
}
