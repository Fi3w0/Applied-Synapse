package com.fiw.synapse.neoforge.gametest;

import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Items as other mods write them: a meal that kills, and a weapon that does not shoot arrows. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class OddItems {
	static Item deadlyMeal;
	static Item snowballGun;

	@SubscribeEvent
	static void register(RegisterEvent event) {
		event.register(Registries.ITEM, helper -> {
			helper.register(id("deadly_meal"), deadlyMeal = new DeadlyMeal(properties("deadly_meal")
					.food(new FoodProperties(6, 1, false))));
			helper.register(id("snowball_gun"), snowballGun = new SnowballGun(properties("snowball_gun")));
		});
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("synapse_gametest", name);
	}

	private static Item.Properties properties(String name) {
		return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
	}

	private static final class DeadlyMeal extends Item {
		DeadlyMeal(Properties properties) {
			super(properties);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
			ItemStack left = super.finishUsingItem(stack, level, eater);
			if (level instanceof ServerLevel server) {
				eater.hurtServer(server, level.damageSources().genericKill(), Float.MAX_VALUE);
			}
			return left;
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

		@Override
		protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float power,
				float uncertainty, float angle, @Nullable LivingEntity target) {
		}
	}

	private OddItems() {
	}
}
