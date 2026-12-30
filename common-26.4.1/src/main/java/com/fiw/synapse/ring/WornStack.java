package com.fiw.synapse.ring;

import java.util.function.Consumer;

import net.minecraft.world.item.ItemStack;

/**
 * A copy of a worn stack (the ring slot or a Curios slot). Change the copy, then call
 * {@link #save()} to write it back to where it is worn.
 */
public record WornStack(ItemStack stack, Consumer<ItemStack> saver) {
	public void save() {
		saver.accept(stack);
	}
}
