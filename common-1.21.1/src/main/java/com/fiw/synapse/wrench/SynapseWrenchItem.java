package com.fiw.synapse.wrench;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * One tool for building a network and defending it: a wrench, a weapon, an iron pickaxe and an iron axe. The tag
 * {@code c:tools/wrench} makes it a wrench for AE2, Create, Mekanism and any mod that reads it. Weapon enchantments come from the item tags;
 * of the mining ones it takes Silk Touch, and Efficiency up to level 3.
 */
public class SynapseWrenchItem extends Item {
	/** Twice a diamond tool. */
	public static final int DURABILITY = 2 * 1561;
	/** The highest level of Efficiency it takes. */
	public static final int MOST_EFFICIENCY = 3;
	private static final float DAMAGE = 5;
	private static final TagKey<Item> FLUIX = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "gems/fluix"));

	public SynapseWrenchItem(Properties properties) {
		super(properties);
	}

	/** The hand itself does 1 damage and has 4 attacks a second. A sword's speed, and like a sword 1 durability a hit. */
	public static Properties tool(Properties properties) {
		return properties.durability(DURABILITY)
				.component(DataComponents.TOOL, new Tool(List.of(
						Tool.Rule.deniesDrops(Tiers.IRON.getIncorrectBlocksForDrops()),
						Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_PICKAXE, Tiers.IRON.getSpeed()),
						Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_AXE, Tiers.IRON.getSpeed())), 1, 1))
				.attributes(DiggerItem.createAttributes(Tiers.IRON, DAMAGE - 1 - Tiers.IRON.getAttackDamageBonus(), -2.4F));
	}

	/** Strips logs and scrapes copper as the axe does. Clicks on network blocks were taken by the wrench before this. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		return Items.IRON_AXE.useOn(context);
	}

	/** The highest level of an enchantment that may go on this stack, where {@code level} is what would go on. */
	public static int limit(ItemStack stack, Holder<Enchantment> enchantment, int level) {
		return stack.getItem() instanceof SynapseWrenchItem && enchantment.is(Enchantments.EFFICIENCY)
				? Math.min(level, MOST_EFFICIENCY) : level;
	}

	/** Brings a wrench's levels back under the limit. */
	public static void limit(ItemStack stack) {
		if (stack.getItem() instanceof SynapseWrenchItem && stack.isEnchanted()) {
			EnchantmentHelper.updateEnchantments(stack, levels -> levels.keySet()
					.forEach(enchantment -> levels.set(enchantment, limit(stack, enchantment, levels.getLevel(enchantment)))));
		}
	}

	@Override
	public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
		return ingredient.is(FLUIX);
	}

	@Override
	public int getEnchantmentValue() {
		return Tiers.IRON.getEnchantmentValue();
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		return true;
	}

	@Override
	public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
	}

	private static boolean isToolEnchantment(Holder<Enchantment> enchantment) {
		return enchantment.is(Enchantments.SILK_TOUCH) || enchantment.is(Enchantments.EFFICIENCY);
	}

	@Override
	public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
		if (enchantment.is(Enchantments.FORTUNE)) {
			return false;
		}
		return isToolEnchantment(enchantment) || super.supportsEnchantment(stack, enchantment);
	}

	@Override
	public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
		return isToolEnchantment(enchantment)
				|| supportsEnchantment(stack, enchantment) && super.isPrimaryItemFor(stack, enchantment);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.applied_synapse.synapse_wrench.tooltip")
				.withStyle(ChatFormatting.GRAY));
	}
}
