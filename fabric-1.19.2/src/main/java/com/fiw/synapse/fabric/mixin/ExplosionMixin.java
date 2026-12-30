package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.security.GuardRules;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;

/** Shielded blocks stay out of an explosion. */
@Mixin(Explosion.class)
abstract class ExplosionMixin {
	@Shadow
	@Final
	private Level level;
	@Shadow
	@Final
	private ObjectArrayList<BlockPos> toBlow;

	@Inject(method = "explode", at = @At("TAIL"))
	private void synapse$keepShielded(CallbackInfo call) {
		if (!level.isClientSide()) {
			toBlow.removeIf(pos -> GuardRules.isShielded(level, pos));
		}
	}
}
