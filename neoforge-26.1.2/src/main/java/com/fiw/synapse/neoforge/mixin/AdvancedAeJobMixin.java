package com.fiw.synapse.neoforge.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.security.CraftHistory;

import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU;
import net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic;
import net.pedroksl.advanced_ae.common.logic.ExecutingCraftingJob;

import appeng.core.network.clientbound.CraftingJobStatusPacket;

/**
 * Craft history for Advanced AE's Quantum Computer, which runs jobs with its own logic instead of
 * AE2's: the same moment as in {@code CraftingCpuLogicMixin}. Applied only next to that mod.
 */
@Mixin(value = AdvCraftingCPULogic.class, remap = false)
abstract class AdvancedAeJobMixin {
	@Shadow
	@Final
	AdvCraftingCPU cpu;

	@Inject(method = "notifyJobOwner", at = @At("HEAD"))
	private void applied_synapse$record(ExecutingCraftingJob job, CraftingJobStatusPacket.Status status,
			CallbackInfo info) {
		AdvancedAeJobAccessor fields = (AdvancedAeJobAccessor) job;
		CraftHistory.record(cpu.getGrid(), cpu.getLevel(), fields.applied_synapse$playerId(),
				fields.applied_synapse$finalOutput(), fields.applied_synapse$link().getCraftingID(), status);
	}
}
