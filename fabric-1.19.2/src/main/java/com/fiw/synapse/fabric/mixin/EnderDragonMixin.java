package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.security.GuardRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;

/** The Ender Dragon does not fly through shielded blocks. */
@Mixin(EnderDragon.class)
abstract class EnderDragonMixin {
	@WrapOperation(method = "checkWalls", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
	private boolean synapse$keepShielded(Level level, BlockPos pos, boolean moved, Operation<Boolean> remove) {
		return !GuardRules.isShielded(level, pos) && remove.call(level, pos, moved);
	}
}
