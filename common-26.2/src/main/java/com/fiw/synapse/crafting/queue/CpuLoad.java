package com.fiw.synapse.crafting.queue;

import java.util.IdentityHashMap;
import java.util.Map;

import com.fiw.synapse.crafting.cpu.CraftingCpus;

import appeng.api.config.CpuSelectionMode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingService;

/**
 * The CPUs of a network that take jobs without a player asking, and how many are at work.
 *
 * @param largestBytes     the biggest job that could run once enough others end
 * @param largestFreeBytes the biggest job that could run now
 */
public record CpuLoad(int total, int busy, long largestBytes, long largestFreeBytes) {
	static final CpuLoad NONE = new CpuLoad(0, 0, 0, 0);

	public static CpuLoad of(ICraftingService crafting) {
		int total = 0;
		int busy = 0;
		long largest = 0;
		long largestFree = 0;
		// Only for computers that split their storage over several CPUs: the sum is their real size.
		Map<Object, Long> shared = null;
		for (ICraftingCPU cpu : crafting.getCpus()) {
			if (cpu.getSelectionMode() == CpuSelectionMode.PLAYER_ONLY) {
				continue;
			}
			total++;
			long bytes = cpu.getAvailableStorage();
			Object computer = CraftingCpus.computer(cpu);
			if (computer != cpu) {
				if (shared == null) {
					shared = new IdentityHashMap<>();
				}
				largest = Math.max(largest, shared.merge(computer, bytes, Long::sum));
			}
			largest = Math.max(largest, bytes);
			if (cpu.isBusy()) {
				busy++;
			} else {
				largestFree = Math.max(largestFree, bytes);
			}
		}
		return new CpuLoad(total, busy, largest, largestFree);
	}
}
