package com.fiw.synapse.forge;

import com.fiw.synapse.wrench.SynapseWrenchItem;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

/** Forge 1.20.1 subclass enforcing Synapse Wrench enchanting rules in tables and anvils. */
final class ForgeSynapseWrenchItem extends SynapseWrenchItem {
	ForgeSynapseWrenchItem(Properties properties) {
		super(properties);
	}

	/** Strips and scrapes like an axe. */
	@Override
	public boolean canPerformAction(ItemStack stack, ToolAction action) {
		return ToolActions.DEFAULT_AXE_ACTIONS.contains(action) || super.canPerformAction(stack, action);
	}

	@Override
	public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
		return SynapseWrenchItem.acceptsEnchantment(enchantment);
	}

	@Override
	public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
		var enchantments = EnchantmentHelper.getEnchantments(book);
		return !enchantments.isEmpty() && enchantments.keySet().stream().allMatch(SynapseWrenchItem::acceptsEnchantment);
	}
}
