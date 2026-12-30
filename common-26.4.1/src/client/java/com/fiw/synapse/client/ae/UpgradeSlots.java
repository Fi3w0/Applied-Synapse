package com.fiw.synapse.client.ae;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import appeng.api.upgrades.Upgrades;
import appeng.client.gui.WidgetContainer;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.ToolboxPanel;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.core.localization.GuiText;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.UpgradeableMenu;

/** AE2's upgrade panel beside a screen, and the Network Tool's cards when the player has one. */
public final class UpgradeSlots {
	private UpgradeSlots() {
	}

	public static void add(WidgetContainer widgets, AEBaseMenu menu, ItemLike machine) {
		widgets.add("upgrades", new UpgradesPanel(menu.getSlots(SlotSemantics.UPGRADE), () -> compatible(machine)));
	}

	public static void add(WidgetContainer widgets, UpgradeableMenu<?> menu, ScreenStyle style) {
		add(widgets, menu, menu.getUpgrades().getUpgradableItem());
		if (menu.getToolbox().isPresent()) {
			widgets.add("toolbox", new ToolboxPanel(style, menu.getToolbox().getName()));
		}
	}

	/** The lines of an empty card slot: every card the machine takes, and how many. */
	public static List<Component> compatible(ItemLike machine) {
		List<Component> lines = new ArrayList<>();
		lines.add(GuiText.CompatibleUpgrades.text());
		lines.addAll(Upgrades.getTooltipLinesForMachine(machine));
		return lines;
	}

	/** The same for a slot that takes only some of the machine's cards. */
	public static List<Component> compatible(ItemLike machine, Predicate<ItemStack> fits) {
		List<Component> lines = new ArrayList<>();
		lines.add(GuiText.CompatibleUpgrades.text());
		for (var item : BuiltInRegistries.ITEM) {
			if (Upgrades.getMaxInstallable(item, machine) > 0 && fits.test(new ItemStack(item))) {
				lines.add(item.getName(new ItemStack(item)).copy().withStyle(ChatFormatting.GRAY));
			}
		}
		return lines;
	}
}
