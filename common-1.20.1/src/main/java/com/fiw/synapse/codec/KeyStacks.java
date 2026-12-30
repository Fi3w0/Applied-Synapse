package com.fiw.synapse.codec;

import java.util.function.Function;

import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;

/** The stack of an item key, only to be looked at. AE2 keeps one for that on Forge, which the loader sets here. */
public final class KeyStacks {
	public static Function<AEItemKey, ItemStack> readOnly = AEItemKey::toStack;

	public static ItemStack of(AEItemKey key) {
		return readOnly.apply(key);
	}

	private KeyStacks() {
	}
}
