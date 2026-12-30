package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.ring.RingService;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Tells the ring that a totem is being used up, while it is still in the hand. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@WrapOperation(method = "checkTotemDeathProtection", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
	private void synapse$totemUsed(ItemStack totem, int count, Operation<Void> shrink) {
		if ((Object) this instanceof Player player) {
			RingService.totemUsed(player, player.getMainHandItem() == totem ? InteractionHand.MAIN_HAND
					: InteractionHand.OFF_HAND);
		}
		shrink.call(totem, count);
	}
}
