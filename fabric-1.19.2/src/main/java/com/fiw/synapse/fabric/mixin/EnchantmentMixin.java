package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.wrench.SynapseWrenchItem;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** The Synapse Wrench takes a weapon's and a tool's enchantments on the anvil, and no others. */
@Mixin(Enchantment.class)
abstract class EnchantmentMixin {
	@ModifyReturnValue(method = "canEnchant", at = @At("RETURN"))
	private boolean synapse$onWrench(boolean fits, ItemStack stack) {
		return stack.getItem() instanceof SynapseWrenchItem ? SynapseWrenchItem.acceptsEnchantment((Enchantment) (Object) this)
				: fits;
	}
}
