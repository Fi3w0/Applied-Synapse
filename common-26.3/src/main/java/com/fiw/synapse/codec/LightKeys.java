package com.fiw.synapse.codec;

import io.netty.buffer.Unpooled;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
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

	public static AEKey of(AEKey key, RegistryAccess registries) {
		if (!(key instanceof AEItemKey item) || !item.hasComponents() || size(key, registries) <= MAX_BYTES) {
			return key;
		}
		AEItemKey plain = AEItemKey.of(item.getItem());
		var name = item.get(DataComponents.CUSTOM_NAME);
		if (name == null) {
			return plain;
		}
		ItemStack stack = plain.toStack();
		stack.set(DataComponents.CUSTOM_NAME, name);
		AEItemKey named = AEItemKey.of(stack);
		return size(named, registries) <= MAX_BYTES ? named : plain;
	}

	private static int size(AEKey key, RegistryAccess registries) {
		var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
		try {
			AEKey.STREAM_CODEC.encode(buffer, key);
			return buffer.readableBytes();
		} finally {
			buffer.release();
		}
	}
}
