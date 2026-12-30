package com.fiw.synapse.scanner;

import java.util.List;

import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.crafting.cpu.CraftingCpus;
import com.fiw.synapse.tooltip.TimeText;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;

/**
 * Crafting jobs that made no progress and waited for the same things for at least the stuck
 * time, the same rule as the Crafting Watchdog. The outline covers the whole crafting CPU;
 * a CPU whose place is not known is left out.
 */
final class CraftingChecks {
	private CraftingChecks() {
	}

	static void check(IGrid grid, NetworkRecord record, long elapsed, long stuckTicks, List<Problem> out) {
		var now = CraftingCpus.jobs(grid, status -> true);
		if (now.isEmpty()) {
			record.jobs.clear();
			return;
		}
		record.jobs.update(now, elapsed);
		for (var stall : record.jobs.stalls()) {
			if (stall.ticks() < stuckTicks) {
				continue;
			}
			Located located = locate(stall.job());
			var status = stall.job().getJobStatus();
			if (located == null || status == null) {
				continue;
			}
			Component name = stall.job().getName() != null ? stall.job().getName()
					: Component.translatable("scanner.applied_synapse.crafting_cpu");
			Component crafting = status.crafting().what().getDisplayName();
			Component detail = CraftingCpus.firstOf(stall.waitingFor())
					.<Component>map(key -> Component.translatable("scanner.applied_synapse.detail.crafting_waiting",
							crafting, key.getDisplayName(), TimeText.ofTicks(stall.ticks())))
					.orElse(Component.translatable("scanner.applied_synapse.detail.crafting_still", crafting,
							TimeText.ofTicks(stall.ticks())));
			out.add(new Problem(located.dimension(), located.box(), name, detail));
		}
	}

	private record Located(ResourceKey<Level> dimension, ProblemBox box) {
	}

	private static Located locate(ICraftingCPU cpu) {
		var place = CraftingCpus.place(cpu);
		if (place == null) {
			return null;
		}
		var min = place.min();
		var max = place.max();
		return new Located(place.level().dimension(), new ProblemBox(ProblemKind.CRAFTING_STUCK,
				min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ()));
	}
}
