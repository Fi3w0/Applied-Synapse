package com.fiw.synapse.scanner;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import appeng.api.ids.AEComponents;

/**
 * What to call an encoded pattern that AE2 can no longer read: the lost recipe's id, or for
 * patterns that carry none, what they make. Names stay components, so each player reads them in
 * their own language.
 */
final class BrokenPatternNames {
	/** Patterns named per provider; the rest are only counted. */
	static final int MAX_LISTED = 3;

	private BrokenPatternNames() {
	}

	static Component describe(ItemStack stack) {
		var crafting = stack.get(AEComponents.ENCODED_CRAFTING_PATTERN);
		if (crafting != null) {
			return Component.literal(crafting.recipeId().identifier().toString());
		}
		var smithing = stack.get(AEComponents.ENCODED_SMITHING_TABLE_PATTERN);
		if (smithing != null) {
			return Component.literal(smithing.recipeId().identifier().toString());
		}
		var stonecutting = stack.get(AEComponents.ENCODED_STONECUTTING_PATTERN);
		if (stonecutting != null) {
			return Component.literal(stonecutting.recipeId().identifier().toString());
		}
		var processing = stack.get(AEComponents.ENCODED_PROCESSING_PATTERN);
		if (processing != null) {
			for (var output : processing.sparseOutputs()) {
				if (output != null) {
					return output.what().getDisplayName();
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
