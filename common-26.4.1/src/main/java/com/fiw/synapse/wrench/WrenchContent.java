package com.fiw.synapse.wrench;

import java.util.function.Supplier;

import net.minecraft.world.item.Item;

/** Registered objects of the Synapse Wrench. The loader module fills these in. */
public final class WrenchContent {
	public static Supplier<Item> wrench;

	private WrenchContent() {
	}
}
