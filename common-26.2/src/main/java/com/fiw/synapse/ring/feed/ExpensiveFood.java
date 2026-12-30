package com.fiw.synapse.ring.feed;

import java.util.Set;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

/**
 * Food worth keeping, of any mod: golden food, food with a coloured name, and food that gives effects. The last
 * also keeps raw chicken and the like out of the player.
 */
final class ExpensiveFood {
	private static final TagKey<Item> GOLDEN = TagKey.create(Registries.ITEM,
			Identifier.fromNamespaceAndPath("c", "foods/golden"));
	/** Words in the ids of golden food whose mod gave it no tag. */
	private static final Set<String> GOLDEN_WORDS = Set.of("gold", "golden", "gilded");

	private ExpensiveFood() {
	}

	static boolean is(ItemStack food) {
		return food.getRarity() != Rarity.COMMON || food.is(GOLDEN) || food.is(ItemTags.PIGLIN_LOVED)
				|| givesEffects(food) || isNamedGolden(food.getItem());
	}

	private static boolean givesEffects(ItemStack food) {
		Consumable consumable = food.get(DataComponents.CONSUMABLE);
		return consumable != null && consumable.onConsumeEffects().stream()
				.anyMatch(ApplyStatusEffectsConsumeEffect.class::isInstance);
	}

	private static boolean isNamedGolden(Item food) {
		for (String word : BuiltInRegistries.ITEM.getKey(food).getPath().split("[_/]")) {
			if (GOLDEN_WORDS.contains(word)) {
				return true;
			}
		}
		return false;
	}
}
