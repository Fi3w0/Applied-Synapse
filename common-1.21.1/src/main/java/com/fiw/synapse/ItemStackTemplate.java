package com.fiw.synapse;

import com.mojang.serialization.Codec;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** An immutable component value. Never share a live cell or hotbar stack with its saved copy. */
public final class ItemStackTemplate {
	public static final Codec<ItemStackTemplate> CODEC = ItemStack.CODEC.xmap(ItemStackTemplate::new, value -> value.stack);
	public static final StreamCodec<RegistryFriendlyByteBuf, ItemStackTemplate> STREAM_CODEC =
			ItemStack.STREAM_CODEC.map(ItemStackTemplate::new, value -> value.stack);
	private final ItemStack stack;

	private ItemStackTemplate(ItemStack stack) {
		this.stack = stack;
	}

	public static ItemStackTemplate fromNonEmptyStack(ItemStack stack) {
		if (stack.isEmpty()) {
			throw new IllegalArgumentException("Expected a non-empty stack");
		}
		return new ItemStackTemplate(stack.copy());
	}

	public ItemStack create() {
		return stack.copy();
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof ItemStackTemplate value && ItemStack.matches(stack, value.stack);
	}

	@Override
	public int hashCode() {
		return 31 * ItemStack.hashItemAndComponents(stack) + stack.getCount();
	}
}
