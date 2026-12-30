package com.fiw.synapse.client.hud;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/** What the food in the player's hand would restore, for the food pane. */
record HeldFood(int food, float saturation) {
	/** Null without food in either hand, or when the player is too full to eat it. */
	@Nullable
	static HeldFood of(Player player) {
		if (!HudSettings.foodDetails) {
			return null;
		}
		for (ItemStack stack : new ItemStack[] { player.getMainHandItem(), player.getOffhandItem() }) {
			FoodProperties held = stack.get(DataComponents.FOOD);
			if (held != null && player.canEat(held.canAlwaysEat())) {
				int now = player.getFoodData().getFoodLevel();
				int food = Math.min(20, now + held.nutrition());
				float saturation = Math.min(food, player.getFoodData().getSaturationLevel() + held.saturation());
				return new HeldFood(food - now, saturation);
			}
		}
		return null;
	}
}
