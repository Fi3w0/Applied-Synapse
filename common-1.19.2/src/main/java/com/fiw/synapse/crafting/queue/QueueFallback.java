package com.fiw.synapse.crafting.queue;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.queue.CraftingQueueRules;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.NetworkGuard;

import net.minecraft.world.entity.player.Player;

import appeng.api.config.CpuSelectionMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.stacks.GenericStack;

/**
 * Decides, on the server, whether a job from AE2's confirm screen goes to a Crafting Queue:
 * only when no CPU can take it now, one could later, and the player may use the queue.
 */
public final class QueueFallback {
	private QueueFallback() {
	}

	@Nullable
	public static CraftingQueueBlockEntity queueFor(IGrid grid, Player player, @Nullable ICraftingPlan plan) {
		if (plan == null || plan.simulation() || !FeatureToggleManager.isEnabled(FeatureId.ME_CRAFTING_QUEUE)) {
			return null;
		}
		GenericStack output = plan.finalOutput();
		if (!CraftingQueueRules.validAmount(output.amount(), output.what().getAmountPerUnit())) {
			return null;
		}
		for (ICraftingCPU cpu : grid.getCraftingService().getCpus()) {
			if (cpu.getAvailableStorage() >= plan.bytes() && !cpu.isBusy()
					&& cpu.getSelectionMode() != CpuSelectionMode.MACHINE_ONLY) {
				return null;
			}
		}
		// The queue never uses a CPU kept for players, and drops a job no CPU could hold. With no
		// CPU at all the job may wait for one to be built.
		var crafting = grid.getCraftingService();
		if (!crafting.getCpus().isEmpty() && CpuLoad.of(crafting).largestBytes() < plan.bytes()) {
			return null;
		}
		int max = CraftingQueueRules.clampMaxQueue(CraftingQueueContent.settings.get().maxQueueSize());
		for (CraftingQueueBlockEntity queue : grid.getActiveMachines(CraftingQueueBlockEntity.class)) {
			NetworkGuard guard = GuardRules.guardOf(queue.getActionableNode());
			if (queue.queue().size() < max && (guard == null || guard.mayUse(player.getUUID()))) {
				return queue;
			}
		}
		return null;
	}
}
