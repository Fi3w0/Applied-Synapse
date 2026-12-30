package com.fiw.synapse.client.hud;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/** What the food in the player's hand would restore, for the food pane. */
record HeldFood(int food, float saturation) {
	@Nullable
	static HeldFood of(Player player) {
		if (!HudSettings.foodDetails) {
			return null;
		}
		for (ItemStack stack : new ItemStack[] { player.getMainHandItem(), player.getOffhandItem() }) {
			FoodProperties held = stack.getItem().getFoodProperties();
			if (held != null && player.canEat(held.canAlwaysEat())) {
				int now = player.getFoodData().getFoodLevel();
				int food = Math.min(20, now + held.getNutrition());
				float addedSat = held.getNutrition() * held.getSaturationModifier() * 2.0F;
				float saturation = Math.min(food, player.getFoodData().getSaturationLevel() + addedSat);
				return new HeldFood(food - now, saturation);
			}
		}
		return null;
	}
}
