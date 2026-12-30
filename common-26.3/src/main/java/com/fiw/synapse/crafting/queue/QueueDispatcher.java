package com.fiw.synapse.crafting.queue;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.queue.CraftingQueueRules;
import com.fiw.synapse.core.queue.QueueDecision;
import com.fiw.synapse.crafting.PlanCheck;
import com.fiw.synapse.grid.GridEnergy;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.CraftingSubmitErrorCode;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.crafting.UnsuitableCpus;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.GenericStack;

/**
 * Evaluates and dispatches the head job of an ME Crafting Queue: sizes plans against active CPUs,
 * rejects oversized or missing-ingredient jobs instead of blocking the queue, and submits ready
 * plans with {@code target = null} so AE2 chooses the CPU.
 */
final class QueueDispatcher {
	private final CraftingQueueBlockEntity host;
	@Nullable
	private PendingCalc pending;
	/** The job planned again because an ingredient went away after its first plan. */
	private long replanned;

	QueueDispatcher(CraftingQueueBlockEntity host) {
		this.host = host;
	}

	boolean hasPending() {
		return pending != null;
	}

	void cancelIfMatching(long jobId) {
		if (pending != null && pending.jobId == jobId) {
			cancelPending();
		}
	}

	void cancelPending() {
		if (pending != null) {
			pending.future.cancel(true);
			pending = null;
		}
	}

	TickRateModulation step(Level level, IGrid grid, List<QueuedCraft> queue) {
		if (pending != null && pending.grid != grid) {
			// The queue was cabled to another network: the plan's patterns are not there.
			cancelPending();
		}
		if (pending != null) {
			if (!pending.future.isDone()) {
				return TickRateModulation.URGENT;
			}
			PendingCalc finished = pending;
			pending = null;
			handleCompleted(grid, queue, finished);
			return queue.isEmpty() ? TickRateModulation.SLEEP : TickRateModulation.SLOWER;
		}
		if (queue.isEmpty()) {
			return TickRateModulation.SLEEP;
		}

		QueuedCraft head = queue.getFirst();
		CpuLoad cpus = CpuLoad.of(grid.getCraftingService());
		if (cpus.total() == 0) {
			return TickRateModulation.SLOWER;
		}
		if (head.estimatedBytes() > 0 && cpus.largestFreeBytes() < head.estimatedBytes()) {
			if (head.estimatedBytes() > cpus.largestBytes()) {
				fail(queue, head, QueueStatus.of("reason.no_large_cpu"));
				return queue.isEmpty() ? TickRateModulation.SLEEP : TickRateModulation.URGENT;
			}
			return TickRateModulation.SLOWER;
		}

		// Asked before the plan, which is the costly part and would be made again on every look.
		if (!hasPower(grid, head)) {
			return TickRateModulation.SLOWER;
		}

		IActionSource source = IActionSource.ofMachine(host);
		Future<ICraftingPlan> future = grid.getCraftingService().beginCraftingCalculation(
				level, () -> source, head.what(), head.amount(), CalculationStrategy.REPORT_MISSING_ITEMS);
		pending = new PendingCalc(head.id(), grid, future, cpus.busy() >= cpus.total());
		return TickRateModulation.URGENT;
	}

	private void handleCompleted(IGrid grid, List<QueuedCraft> queue, PendingCalc calc) {
		int idx = QueuedCraft.indexOf(queue, calc.jobId);
		if (idx != 0) {
			// Gone, or no longer the first: another job was moved before it.
			return;
		}
		QueuedCraft job = queue.get(idx);
		ICraftingPlan plan;
		try {
			plan = calc.future.get();
		} catch (InterruptedException | ExecutionException e) {
			fail(queue, job, QueueStatus.of("reason.calculation"));
			return;
		}

		CpuLoad cpus = CpuLoad.of(grid.getCraftingService());
		QueueDecision decision = CraftingQueueRules.classify(
				plan.simulation(), plan.bytes(), cpus.largestBytes(), cpus.total(), cpus.busy());

		switch (decision) {
			case FAIL_MISSING_ITEMS -> {
				// The plan knows only what was there when it was begun. A job that ended since may have
				// brought what it misses, so the job stays for a new plan, now with a CPU free.
				if (!calc.allBusy) {
					fail(queue, job, QueueStatus.missing(plan.missingItems()));
				}
			}
			case FAIL_TOO_BIG -> fail(queue, job,
					QueueStatus.of("reason.too_big", plan.bytes(), cpus.largestBytes()));
			case WAIT_FOR_CPU -> {
				queue.set(idx, job.withEstimatedBytes(Math.max(1L, plan.bytes())));
				host.setChanged();
			}
			case START_NOW -> submit(grid, queue, idx, job, plan, cpus);
		}
	}

	private void submit(IGrid grid, List<QueuedCraft> queue, int idx, QueuedCraft job,
			ICraftingPlan plan, CpuLoad cpus) {
		if (!hasPower(grid, job)) {
			return;
		}

		if (!PlanCheck.stillFits(grid, plan, IActionSource.ofMachine(host))) {
			if (replanned == job.id()) {
				fail(queue, job, QueueStatus.of("reason.missing"));
			}
			// Taken since the plan was made. Another way to craft it may be left: only a new plan tells.
			replanned = job.id();
			return;
		}

		// Submitted as a machine, so CPUs kept for players stay free, but owned by who asked for it.
		ICraftingSubmitResult result = JobOwner.with(job.player().orElse(null), () -> grid.getCraftingService()
				.submitJob(plan, null, null, true, IActionSource.ofMachine(host)));
		if (result.successful()) {
			GridEnergy.spend(grid.getEnergyService(), energyCost());
			queue.remove(idx);
			host.recordStatus(QueueStatus.job("started", job), false);
			host.setChanged();
			return;
		}

		CraftingSubmitErrorCode code = result.errorCode();
		if (shouldWait(code, result.errorDetail(), plan.bytes(), cpus)) {
			queue.set(idx, job.withEstimatedBytes(Math.max(1L, plan.bytes())));
			host.setChanged();
			return;
		}
		if (code == CraftingSubmitErrorCode.MISSING_INGREDIENT && replanned != job.id()) {
			// Taken since the plan was made. Another way to craft it may be left: only a new plan tells.
			replanned = job.id();
			return;
		}
		fail(queue, job, code == CraftingSubmitErrorCode.MISSING_INGREDIENT
				&& result.errorDetail() instanceof GenericStack missing ? QueueStatus.missing(missing, 0) : errorLabel(code));
	}

	/** Whether the network can pay for the start of a job; the screen tells when it waits for that. */
	private boolean hasPower(IGrid grid, QueuedCraft job) {
		if (GridEnergy.has(grid.getEnergyService(), energyCost())) {
			return true;
		}
		host.recordStatus(QueueStatus.of("waiting_power", job.what().getDisplayName()), true);
		return false;
	}

	private static double energyCost() {
		return Math.max(0.0, CraftingQueueContent.settings.get().dispatchEnergyCost());
	}

	private void fail(List<QueuedCraft> queue, QueuedCraft job, Component reason) {
		int idx = QueuedCraft.indexOf(queue, job.id());
		if (idx >= 0) {
			queue.remove(idx);
		}
		host.recordStatus(QueueStatus.job("failed", job, reason), true);
		host.setChanged();
	}

	private static boolean shouldWait(@Nullable CraftingSubmitErrorCode code, @Nullable Object detail,
			long planBytes, CpuLoad cpus) {
		if (planBytes > cpus.largestBytes()) {
			return false;
		}
		if (code == CraftingSubmitErrorCode.CPU_BUSY) {
			return true;
		}
		if (code == CraftingSubmitErrorCode.NO_SUITABLE_CPU_FOUND && detail instanceof UnsuitableCpus u) {
			// A computer that runs many jobs is never busy: jobs on it can leave too little storage.
			return u.busy() > 0 || u.tooSmall() > 0 && planBytes > cpus.largestFreeBytes();
		}
		return false;
	}

	private static Component errorLabel(@Nullable CraftingSubmitErrorCode code) {
		if (code == null) {
			return QueueStatus.of("reason.rejected");
		}
		return QueueStatus.of("reason." + switch (code) {
			case INCOMPLETE_PLAN, MISSING_INGREDIENT -> "missing";
			case NO_CPU_FOUND, CPU_OFFLINE -> "no_cpu";
			case CPU_TOO_SMALL -> "no_large_cpu";
			case NO_SUITABLE_CPU_FOUND -> "no_suitable";
			case CPU_BUSY -> "busy";
		});
	}

	/** @param allBusy no CPU was free when the plan was begun, so one may have delivered since */
	private record PendingCalc(long jobId, IGrid grid, Future<ICraftingPlan> future, boolean allBusy) {
	}
}
