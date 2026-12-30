package com.fiw.synapse.gametest;

import net.minecraft.world.damagesource.DamageSource;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;

/** Items as other mods write them: a meal that kills, and a weapon that does not shoot arrows. */
final class OddItems {
	static Item deadlyMeal;
	static Item uneatable;
	static Item snowballGun;

	static void register(BiConsumer<ResourceLocation, Item> registry) {
		registry.accept(id("uneatable"), uneatable = new Item(new Item.Properties()
				.food(new FoodProperties.Builder().nutrition(6).saturationMod(1).build())) {
			@Override
			public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
				return net.minecraft.world.item.UseAnim.NONE;
			}
		});
		registry.accept(id("deadly_meal"), deadlyMeal = new DeadlyMeal(properties("deadly_meal")
				.food(new FoodProperties.Builder().nutrition(6).saturationMod(1).build())));
		registry.accept(id("snowball_gun"), snowballGun = new SnowballGun(properties("snowball_gun")));
	}

	private static ResourceLocation id(String name) {
		return new ResourceLocation("synapse_gametest", name);
	}

	private static Item.Properties properties(String name) {
		return new Item.Properties();
	}

	private static final class DeadlyMeal extends Item {
		DeadlyMeal(Properties properties) {
			super(properties);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
			boolean bowl = stack.getOrCreateTag().getBoolean("bowl");
			ItemStack left = super.finishUsingItem(stack, level, eater);
			if (level instanceof ServerLevel server) {
				eater.hurt(DamageSource.OUT_OF_WORLD, Float.MAX_VALUE);
			}
			return bowl && left.isEmpty() ? new ItemStack(Items.BOWL) : left;
		}
	}

	private static final class SnowballGun extends ProjectileWeaponItem {
		SnowballGun(Properties properties) {
			super(properties);
		}

		@Override
		public Predicate<ItemStack> getAllSupportedProjectiles() {
			return stack -> stack.is(Items.SNOWBALL);
		}

		@Override
		public int getDefaultProjectileRange() {
			return 8;
		}
	}

	private OddItems() {
	}
}
