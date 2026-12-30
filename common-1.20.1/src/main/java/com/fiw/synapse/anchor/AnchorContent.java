package com.fiw.synapse.anchor;

import java.util.function.Supplier;

import net.minecraft.world.item.Item;

/** Registered objects of the Anchor Checker. The loader module fills these in. */
public final class AnchorContent {
	public static Supplier<Item> anchorChecker;

	private AnchorContent() {
	}
}
