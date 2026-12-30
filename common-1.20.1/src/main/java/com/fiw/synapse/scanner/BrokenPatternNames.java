package com.fiw.synapse.scanner;

import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.GenericStack;

/**
 * What to call an encoded pattern that AE2 can no longer read: the lost recipe's id, or for
 * patterns that carry none, what they make. Names stay components, so each player reads them in
 * their own language.
 */
final class BrokenPatternNames {
	static final int MAX_LISTED = 3;

	private BrokenPatternNames() {
	}

	static Component describe(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		if (tag != null) {
			if (tag.contains("recipe", Tag.TAG_STRING)) {
				String recipeId = tag.getString("recipe");
				if (!recipeId.isEmpty()) {
					return Component.literal(recipeId);
				}
			}
			if (tag.contains("out", Tag.TAG_LIST)) {
				ListTag outputs = tag.getList("out", Tag.TAG_COMPOUND);
				for (int i = 0; i < outputs.size(); i++) {
					GenericStack output = GenericStack.readTag(outputs.getCompound(i));
					if (output != null) {
						return output.what().getDisplayName();
					}
				}
			}
		}
		return stack.getHoverName();
	}

	static Component list(List<Component> names) {
		int shown = Math.min(MAX_LISTED, names.size());
		MutableComponent list = Component.empty();
		for (int i = 0; i < shown; i++) {
			list.append(i == 0 ? "" : ", ").append(names.get(i));
		}
		return names.size() > shown ? list.append(" (+" + (names.size() - shown) + ")") : list;
	}
}
