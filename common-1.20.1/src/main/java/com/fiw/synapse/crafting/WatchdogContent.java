package com.fiw.synapse.crafting;

import java.util.function.Supplier;

import com.fiw.synapse.ItemTagData;
import com.mojang.serialization.Codec;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Registered objects of the Crafting Watchdog. The loader module fills these in. */
public final class WatchdogContent {
	public static Supplier<Item> item;
	public static final ItemTagData<Integer> exportedSeconds = new ItemTagData<>("exported_watchdog_seconds", Codec.INT);
	public static Supplier<MenuType<CraftingWatchdogMenu>> menu;

	private WatchdogContent() {
	}
}
