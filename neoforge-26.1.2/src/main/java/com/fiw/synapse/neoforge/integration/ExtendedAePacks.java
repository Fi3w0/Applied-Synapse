package com.fiw.synapse.neoforge.integration;

import com.glodblock.github.extendedae.common.EAESingletons;
import com.glodblock.github.extendedae.common.items.ItemMEPackingTape;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** ExtendedAE's packed devices: a part packed with its tape goes on a cable straight from the package. */
final class ExtendedAePacks {
	static ItemStack placedPart(ItemStack stack) {
		// Every right-click asks, and nearly all are about another item.
		if (!stack.is(EAESingletons.PACKAGE.asItem())) {
			return stack;
		}
		ItemMEPackingTape.PartPackageData part = stack.get(EAESingletons.TAPE_PART_DATA);
		return part == null ? stack : new ItemStack(BuiltInRegistries.ITEM.getValue(part.id()));
	}

	private ExtendedAePacks() {
	}
}
