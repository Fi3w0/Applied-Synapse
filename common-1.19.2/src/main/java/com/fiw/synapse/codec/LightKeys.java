package com.fiw.synapse.codec;

import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/**
 * Items for lists that are only looked at but saved with a chunk and sent whole, such as the access
 * log. An item heavy with data, such as a full shulker box or a long book, becomes the plain item
 * with its name.
 */
public final class LightKeys {
	private static final int MAX_BYTES = 1024;

	private LightKeys() {
	}

	public static AEKey of(AEKey key) {
		if (!(key instanceof AEItemKey item) || !item.hasTag() || size(key) <= MAX_BYTES) {
			return key;
		}
		AEItemKey plain = AEItemKey.of(item.getItem());
		CompoundTag display = item.getTag().getCompound(ItemStack.TAG_DISPLAY);
		if (!display.contains(ItemStack.TAG_DISPLAY_NAME, Tag.TAG_STRING)) {
			return plain;
		}
		ItemStack stack = plain.toStack();
		stack.getOrCreateTagElement(ItemStack.TAG_DISPLAY).putString(ItemStack.TAG_DISPLAY_NAME,
				display.getString(ItemStack.TAG_DISPLAY_NAME));
		AEItemKey named = AEItemKey.of(stack);
		return size(named) <= MAX_BYTES ? named : plain;
	}

	private static int size(AEKey key) {
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			AEKey.writeKey(buffer, key);
			return buffer.readableBytes();
		} finally {
			buffer.release();
		}
	}
}
