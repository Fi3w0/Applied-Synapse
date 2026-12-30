package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.ring.Overflow;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** The Overflow card takes an item before the inventory does. */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
	@Shadow
	private int pickupDelay;

	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void synapse$overflow(Player player, CallbackInfo call) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (!self.level().isClientSide() && pickupDelay <= 0 && Overflow.mayPickUp(player, self)
				&& Overflow.pickUp(player, self)) {
			call.cancel();
		}
	}
}
