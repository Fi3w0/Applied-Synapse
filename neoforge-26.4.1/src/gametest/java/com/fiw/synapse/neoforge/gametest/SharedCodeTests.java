package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.Map;

import com.fiw.synapse.core.StallTracker;
import com.fiw.synapse.crafting.cpu.CraftingCpus;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import appeng.api.config.CpuSelectionMode;
import appeng.api.networking.crafting.CraftingJobStatus;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/** Tests of code that several parts of the mod use. */
final class SharedCodeTests {
	/** A crafting CPU of a mod nobody wrote a reader for: only AE2's public status tells its jobs apart. */
	private record UnknownCpu() implements ICraftingCPU {
		@Override
		public boolean isBusy() {
			return true;
		}

		@Override
		public CraftingJobStatus getJobStatus() {
			return null;
		}

		@Override
		public void cancelJob() {
		}

		@Override
		public long getAvailableStorage() {
			return 0;
		}

		@Override
		public int getCoProcessors() {
			return 0;
		}

		@Override
		public Component getName() {
			return null;
		}

		@Override
		public CpuSelectionMode getSelectionMode() {
			return CpuSelectionMode.ANY;
		}
	}

	/**
	 * The Network Scanner went by the job id alone, which such a CPU does not have: a new job that had come just
	 * as far as the old one took over its waiting time. The Crafting Watchdog did not.
	 */
	static void anotherJobIsNotTheSameStall(GameTestHelper helper) {
		ICraftingCPU cpu = new UnknownCpu();
		StallTracker<ICraftingCPU, AEKey> jobs = new StallTracker<>();
		jobs.update(Map.of(cpu, CraftingCpus.snapshot(cpu, making(AEItemKey.of(Items.STICK), 100))), 20);
		jobs.update(Map.of(cpu, CraftingCpus.snapshot(cpu, making(AEItemKey.of(Items.STICK), 200))), 20);
		check(helper, jobs.longest().orElseThrow().ticks() == 20, "the same job is not counted on");
		jobs.update(Map.of(cpu, CraftingCpus.snapshot(cpu, making(AEItemKey.of(Items.CHEST), 300))), 20);
		check(helper, jobs.longest().orElseThrow().ticks() == 0, "a new job took over the wait of the old one");
		helper.succeed();
	}

	private static CraftingJobStatus making(AEKey what, long nanos) {
		return new CraftingJobStatus(new GenericStack(what, 1), 1, 0, nanos);
	}

	private SharedCodeTests() {
	}
}
