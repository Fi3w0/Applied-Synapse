package com.fiw.synapse.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.wrench.SynapseWrenchItem;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

/** The enchanting table offers a Synapse Wrench no level above its limit. */
@Mixin(EnchantmentHelper.class)
abstract class WrenchTableMixin {
	@ModifyReturnValue(method = "getAvailableEnchantmentResults", at = @At("RETURN"))
	private static List<EnchantmentInstance> synapse$wrenchLimit(List<EnchantmentInstance> offers, int cost, ItemStack stack) {
		if (stack.getItem() instanceof SynapseWrenchItem) {
			offers.replaceAll(offer -> new EnchantmentInstance(offer.enchantment(),
					SynapseWrenchItem.limit(stack, offer.enchantment(), offer.level())));
		}
		return offers;
	}
}
