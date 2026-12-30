package com.fiw.synapse.neoforge.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.admin.FeatureToggleManager;

import net.pedroksl.advanced_ae.common.entities.QuantumCrafterEntity;

/**
 * Advanced AE's Quantum Crafter works from its own patterns without asking the network: it does not
 * make an item an admin switched off. Applied only next to that mod.
 */
@Mixin(value = QuantumCrafterEntity.class, remap = false)
abstract class AdvancedAeCrafterMixin {
	@Inject(method = "maximumCraftableAmount", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$switchedOff(QuantumCrafterEntity.CraftingJob job,
			CallbackInfoReturnable<Integer> info) {
		if (job != null && job.pattern != null
				&& !FeatureToggleManager.mayCraft(job.pattern.getPrimaryOutput().what())) {
			info.setReturnValue(0);
		}
	}
}
