package com.fiw.synapse.community;

import java.util.function.Supplier;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Registered objects of the Community Terminal. The loader module fills these in. */
public final class CommunityContent {
	public static Supplier<Item> item;
	public static Supplier<MenuType<CommunityTerminalMenu>> menu;
	public static Supplier<MenuType<CommunitySettingsMenu>> settingsMenu;
	public static Supplier<MenuType<CommunityLogMenu>> logMenu;

	private CommunityContent() {
	}
}
