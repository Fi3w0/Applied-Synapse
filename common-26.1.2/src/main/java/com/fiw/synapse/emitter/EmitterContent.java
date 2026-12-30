package com.fiw.synapse.emitter;

import java.util.function.Supplier;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Registered objects of the Analog Level Emitter. The loader module fills these in. */
public final class EmitterContent {
	public static Supplier<Item> item;
	public static Supplier<DataComponentType<AnalogBounds>> exportedBounds;
	public static Supplier<MenuType<AnalogLevelEmitterMenu>> menu;

	private EmitterContent() {
	}
}
