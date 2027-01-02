package com.fiw.synapse.wrench;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import appeng.core.definitions.AEItems;

/**
 * One tool for building a network and defending it: a wrench, a weapon, an iron pickaxe and an iron axe. The tag
 * {@code forge:tools/wrench} makes it a wrench for AE2, Create, Mekanism and any mod that reads it. Weapon enchantments and durability enchantments apply;
 * of the mining ones it takes Silk Touch, and Efficiency up to level 3.
 */
public class SynapseWrenchItem extends DiggerItem {
	/** Twice a diamond tool. */
	public static final int DURABILITY = 2 * 1561;
	/** The highest level of Efficiency it takes. */
	public static final int MOST_EFFICIENCY = 3;
	private static final float DAMAGE = 5;
	private static final TagKey<Item> FLUIX = TagKey.create(Registry.ITEM_REGISTRY, new ResourceLocation("forge", "gems/fluix"));
	/** What a pickaxe and what an axe mines. */
	private static final TagKey<Block> MINES = TagKey.create(Registry.BLOCK_REGISTRY,
			new ResourceLocation(AppliedSynapse.MOD_ID, "mineable/synapse_wrench"));
	private static final Tier WRENCH_TIER = new Tier() {
		@Override
		public int getUses() {
			return DURABILITY;
		}

		@Override
		public float getSpeed() {
			return Tiers.IRON.getSpeed();
		}

		@Override
		public float getAttackDamageBonus() {
			return Tiers.IRON.getAttackDamageBonus();
		}

		@Override
		public int getLevel() {
			return Tiers.IRON.getLevel();
		}

		@Override
		public int getEnchantmentValue() {
			return Tiers.IRON.getEnchantmentValue();
		}

		@Override
		public Ingredient getRepairIngredient() {
			return Ingredient.of(AEItems.FLUIX_CRYSTAL.asItem());
		}
	};

	public SynapseWrenchItem(Properties properties) {
		super(DAMAGE - 1 - Tiers.IRON.getAttackDamageBonus(), -2.4F, WRENCH_TIER, MINES,
				properties.durability(DURABILITY));
	}

	public static Properties tool(Properties properties) {
		return properties.durability(DURABILITY);
	}

	/** Strips logs and scrapes copper as the axe does. Clicks on network blocks were taken by the wrench before this. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		return Items.IRON_AXE.useOn(context);
	}

	/** The highest level of an enchantment that may go on this stack, where {@code level} is what would go on. */
	public static int limit(ItemStack stack, Enchantment enchantment, int level) {
		return stack.getItem() instanceof SynapseWrenchItem && enchantment == Enchantments.BLOCK_EFFICIENCY
				? Math.min(level, MOST_EFFICIENCY) : level;
	}

	/** Brings a wrench's levels back under the limit. */
	public static void limit(ItemStack stack) {
		if (stack.getItem() instanceof SynapseWrenchItem && stack.isEnchanted()) {
			var levels = EnchantmentHelper.getEnchantments(stack);
			levels.replaceAll((enchantment, level) -> limit(stack, enchantment, level));
			EnchantmentHelper.setEnchantments(levels, stack);
		}
	}

	@Override
	public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
		return ingredient.is(AEItems.FLUIX_CRYSTAL.asItem()) || ingredient.is(FLUIX);
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		stack.hurtAndBreak(1, attacker, entity -> entity.broadcastBreakEvent(EquipmentSlot.MAINHAND));
		return true;
	}

	public static boolean acceptsEnchantment(Enchantment enchantment) {
		if (enchantment == Enchantments.BLOCK_FORTUNE) {
			return false;
		}
		if (enchantment == Enchantments.SILK_TOUCH || enchantment == Enchantments.BLOCK_EFFICIENCY) {
			return true;
		}
		EnchantmentCategory cat = enchantment.category;
		return cat == EnchantmentCategory.WEAPON || cat == EnchantmentCategory.BREAKABLE
				|| cat == EnchantmentCategory.VANISHABLE;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.applied_synapse.synapse_wrench.tooltip")
				.withStyle(ChatFormatting.GRAY));
	}
}
