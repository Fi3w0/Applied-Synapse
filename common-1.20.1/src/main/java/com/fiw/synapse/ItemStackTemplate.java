package com.fiw.synapse;

import java.util.Objects;

import com.fiw.synapse.codec.BufCodec;
import com.mojang.serialization.Codec;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** An immutable saved item value. Never share a live cell or hotbar stack with its saved copy. */
public final class ItemStackTemplate {
	public static final Codec<ItemStackTemplate> CODEC = ItemStack.CODEC.xmap(ItemStackTemplate::new, value -> value.stack);
	public static final BufCodec<FriendlyByteBuf, ItemStackTemplate> STREAM_CODEC = BufCodec.of(
			(buf, value) -> buf.writeItem(value.stack),
			buf -> new ItemStackTemplate(buf.readItem()));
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
		return Objects.hash(stack.getItem(), stack.getTag(), stack.getCount());
	}
}
