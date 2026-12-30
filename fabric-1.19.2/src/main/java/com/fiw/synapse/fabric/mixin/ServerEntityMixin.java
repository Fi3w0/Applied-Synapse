package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.fabric.ring.RingAttachments;

import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Tells a player about the ring of one who comes into view. Fabric's own event for this comes before the
 * packet that adds the other player, so a message sent from there finds nobody on the client.
 */
@Mixin(ServerEntity.class)
abstract class ServerEntityMixin {
	@Shadow
	@Final
	private Entity entity;

	@Inject(method = "addPairing", at = @At("TAIL"))
	private void synapse$showRing(ServerPlayer viewer, CallbackInfo info) {
		if (entity instanceof Player wearer) {
			RingAttachments.comesIntoView(viewer, wearer);
		}
	}
}
