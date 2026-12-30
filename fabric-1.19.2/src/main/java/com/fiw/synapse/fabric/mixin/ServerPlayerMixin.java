package com.fiw.synapse.fabric.mixin;

import java.util.OptionalInt;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.fabric.security.SecurityEvents;
import com.fiw.synapse.ring.RingDeath;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;

/** Asks the guard the moment a menu has opened, and puts the ring with the inventory as a death begins. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	/** No event for it: Fabric's own one comes after a grave mod may have taken the inventory. */
	@Inject(method = "die", at = @At("HEAD"))
	private void synapse$deathBegins(DamageSource source, CallbackInfo call) {
		RingDeath.begins((ServerPlayer) (Object) this);
	}

	@Inject(method = "openMenu", at = @At("RETURN"))
	private void synapse$opened(MenuProvider provider, CallbackInfoReturnable<OptionalInt> call) {
		if (call.getReturnValue().isPresent()) {
			SecurityEvents.menuOpened((ServerPlayer) (Object) this);
		}
	}
}
