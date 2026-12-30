package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.admin.FeatureToggleManager;

import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;

/**
 * A Molecular Assembler with a pattern of its own never asks the network, so {@link CraftingServiceMixin}
 * does not see it make an item an admin switched off. Work a pattern provider gave it still ends.
 */
@Mixin(MolecularAssemblerBlockEntity.class)
abstract class MolecularAssemblerMixin {
	@Shadow
	private IMolecularAssemblerSupportedPattern myPlan;
	@Shadow
	private boolean forcePlan;

	@Inject(remap = false, method = "hasMats", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$switchedOff(CallbackInfoReturnable<Boolean> info) {
		if (!forcePlan && myPlan != null && !FeatureToggleManager.mayCraft(myPlan.getPrimaryOutput().what())) {
			info.setReturnValue(false);
		}
	}
}
