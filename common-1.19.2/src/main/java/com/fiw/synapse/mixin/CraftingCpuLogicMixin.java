package com.fiw.synapse.mixin;

import com.fiw.synapse.crafting.CraftId;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.crafting.queue.JobOwner;
import com.fiw.synapse.security.CraftHistory;

import appeng.api.features.IPlayerRegistry;
import appeng.core.sync.packets.CraftingJobStatusPacket;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.crafting.execution.ExecutingCraftingJob;
import appeng.me.cluster.implementations.CraftingCPUCluster;

/**
 * Craft history: AE2 tells a job's player when the job starts, finishes or is
 * cancelled, in one private method. The same moment goes to the access log.
 */
@Mixin(CraftingCpuLogic.class)
abstract class CraftingCpuLogicMixin {
	@Shadow
	@Final
	CraftingCPUCluster cluster;

	@Inject(remap = false, method = "notifyJobOwner", at = @At("HEAD"))
	private void applied_synapse$record(ExecutingCraftingJob job, CraftingJobStatusPacket.Status status,
			CallbackInfo info) {
		ExecutingCraftingJobAccessor fields = (ExecutingCraftingJobAccessor) job;
		if (status == CraftingJobStatusPacket.Status.STARTED && fields.applied_synapse$playerId() == null
				&& JobOwner.current() != null) {
			// Before AE2 reads it: the player then gets AE2's own notices too, and the job saves its owner.
			fields.applied_synapse$setPlayerId(
					IPlayerRegistry.getMapping(cluster.getLevel()).getPlayerId(JobOwner.current()));
		}
		CraftHistory.record(cluster.getGrid(), cluster.getLevel(), fields.applied_synapse$playerId(),
				fields.applied_synapse$finalOutput(), CraftId.of(fields.applied_synapse$link()), status);
	}
}
