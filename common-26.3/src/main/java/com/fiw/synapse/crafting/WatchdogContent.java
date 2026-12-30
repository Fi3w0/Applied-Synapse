package com.fiw.synapse.crafting;

import java.util.function.Supplier;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Registered objects of the Crafting Watchdog. The loader module fills these in. */
public final class WatchdogContent {
	public static Supplier<Item> item;
	public static Supplier<DataComponentType<Integer>> exportedSeconds;
	public static Supplier<MenuType<CraftingWatchdogMenu>> menu;

	private WatchdogContent() {
	}
}
