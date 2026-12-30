package com.fiw.synapse.card;

import java.util.function.Supplier;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Registered objects of the Regulator Card. The loader module fills these in. */
public final class CardContent {
	public static Supplier<Item> regulator;
	public static Supplier<MenuType<RegulatorMenu>> regulatorMenu;
	/** The same screen for a card installed in a Rule bus. */
	public static Supplier<MenuType<RegulatorMenu>> busRegulatorMenu;
	public static Supplier<DataComponentType<Integer>> regulatorLimit;

	private CardContent() {
	}
}
