package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.wrench.SynapseWrenchItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** The same in the enchanting table. */
@Mixin(EnchantmentHelper.class)
abstract class EnchantmentHelperMixin {
	@WrapOperation(method = "getAvailableEnchantmentResults", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/EnchantmentCategory;canEnchant(Lnet/minecraft/world/item/Item;)Z"))
	private static boolean synapse$onWrench(EnchantmentCategory category, Item item, Operation<Boolean> fits,
			@Local Enchantment enchantment) {
		return item instanceof SynapseWrenchItem ? SynapseWrenchItem.acceptsEnchantment(enchantment)
				: fits.call(category, item);
	}
}
