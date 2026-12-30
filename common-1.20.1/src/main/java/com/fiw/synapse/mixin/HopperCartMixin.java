package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.security.GuardRules;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/** A hopper minecart does not pull storage cells out of a guarded network. Hopper blocks are checked when placed. */
@Mixin(HopperBlockEntity.class)
public abstract class HopperCartMixin {
	@Inject(method = "suckInItems", at = @At("HEAD"), cancellable = true)
	private static void synapse$guardCells(Level level, Hopper hopper, CallbackInfoReturnable<Boolean> callback) {
		if (!(hopper instanceof HopperBlockEntity) && !GuardRules.mayCartTake(level,
				BlockPos.containing(hopper.getLevelX(), hopper.getLevelY() + 1, hopper.getLevelZ()))) {
			callback.setReturnValue(false);
		}
	}
}
