package com.fiw.synapse.forge.integration;

import com.glodblock.github.extendedae.common.EPPItemAndBlock;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** ExtendedAE's packed devices: a part packed with its tape goes on a cable straight from the package. */
final class ExtendedAePacks {
	static ItemStack placedPart(ItemStack stack) {
		// Every right-click asks, and nearly all are about another item.
		if (!stack.is(EPPItemAndBlock.PACKAGE)) {
			return stack;
		}
		CompoundTag tag = stack.getTag();
		ResourceLocation id = tag != null && tag.getBoolean("part") ? ResourceLocation.tryParse(tag.getString("id")) : null;
		return id == null ? stack : new ItemStack(BuiltInRegistries.ITEM.get(id));
	}

	private ExtendedAePacks() {
	}
}
