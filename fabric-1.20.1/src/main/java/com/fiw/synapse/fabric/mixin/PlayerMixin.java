package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.fabric.PlayerTicks;
import com.fiw.synapse.fabric.ring.RingEvents;
import com.fiw.synapse.ring.ArrowSupply;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A player's own tick, the arrow for an empty quiver, and what falls at death. Fabric has no events for them. */
@Mixin(Player.class)
abstract class PlayerMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void synapse$afterTick(CallbackInfo call) {
		if ((Object) this instanceof ServerPlayer player) {
			PlayerTicks.run(player);
		}
	}

	@ModifyReturnValue(method = "getProjectile", at = @At("RETURN"))
	private ItemStack synapse$arrowFromNetwork(ItemStack found, ItemStack weapon) {
		return found.isEmpty() ? ArrowSupply.supply((Player) (Object) this, weapon) : found;
	}

	@Inject(method = "dropEquipment", at = @At("TAIL"))
	private void synapse$dropRing(CallbackInfo call) {
		Player self = (Player) (Object) this;
		if (!self.level().isClientSide()) {
			RingEvents.dropRingSlot(self);
		}
	}
}
