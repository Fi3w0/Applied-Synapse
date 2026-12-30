package com.fiw.synapse;

import net.minecraft.world.item.ItemStack;

/** What later versions can do with an item stack themselves. */
public final class Stacks {
	/** The same item, {@code count} of it. */
	public static ItemStack copy(ItemStack stack, int count) {
		ItemStack copy = stack.copy();
		copy.setCount(count);
		return copy;
	}

	private Stacks() {
	}
}
