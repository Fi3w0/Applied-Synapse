package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.wrench.SynapseWrenchItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.Holder;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * The anvil stops at the Synapse Wrench's own highest level, and charges for that one. Apotheosis and others
 * rewrite the call this wraps, so the wrap is optional and the result is checked again.
 */
@Mixin(AnvilMenu.class)
abstract class WrenchAnvilMixin {
	@WrapOperation(method = "createResultInternal", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
	private int synapse$wrenchLimit(Enchantment enchantment, Operation<Integer> most,
			@Local(ordinal = 0) Holder<Enchantment> holder) {
		return SynapseWrenchItem.limit(((AnvilMenu) (Object) this).getSlot(0).getItem(), holder, most.call(enchantment));
	}

	@Inject(method = "createResultInternal", at = @At("RETURN"))
	private void synapse$wrenchResult(CallbackInfo callback) {
		SynapseWrenchItem.limit(((AnvilMenu) (Object) this).getSlot(2).getItem());
	}
}
