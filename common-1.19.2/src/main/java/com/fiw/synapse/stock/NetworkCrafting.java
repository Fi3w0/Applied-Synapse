package com.fiw.synapse.stock;

import org.jetbrains.annotations.Nullable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.Predicate;

import com.fiw.synapse.crafting.PlanCheck;
import com.fiw.synapse.crafting.queue.CpuLoad;

import net.minecraft.server.level.ServerLevel;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;

/**
 * Hands a craft to the network's own autocrafting when it can do it: a fitting pattern and a
 * free CPU. One request per rule row at a time.
 */
final class NetworkCrafting {
	/** Passes the built-in crafter takes over after a request that AE2 could not run. */
	private static final int RETRY_PASSES = 12;

	@SuppressWarnings("unchecked")
	private final Future<ICraftingPlan>[] plans = new Future[StockRules.SIZE];
	private final AEKey[] planned = new AEKey[StockRules.SIZE];
	/** The network of the running plans: its patterns mean nothing on another one. */
	private IGrid plannedOn;
	private final int[] wait = new int[StockRules.SIZE];
	/** The largest amount to ask for after a plan that no free CPU could hold, 0 for no limit. */
	private final long[] most = new long[StockRules.SIZE];
	/** The free CPU storage that limit was worked out for. */
	private final long[] mostFor = new long[StockRules.SIZE];

	/**
	 * Plans on one pass and submits on a later one.
	 *
	 * @param usable which patterns that make {@code key} do the job the rule needs
	 * @return true when AE2 has the craft in hand, false to do it in the block
	 */
	boolean take(IGrid grid, ServerLevel level, IActionSource source, int row, AEKey key, long amount,
			Predicate<IPatternDetails> usable) {
		if (grid != plannedOn) {
			forgetPlans();
			plannedOn = grid;
		}
		ICraftingService service = grid.getCraftingService();
		long room = CpuLoad.of(service).largestFreeBytes();
		if (!key.equals(planned[row]) || room > mostFor[row]) {
			most[row] = 0;
		}
		Future<ICraftingPlan> running = plans[row];
		if (running != null) {
			if (!running.isDone()) {
				return true;
			}
			plans[row] = null;
			ICraftingPlan plan = result(running);
			// A plan for something no longer needed is dropped, and asked for again if still short.
			if (key.equals(planned[row]) && !underWay(service, key)
					&& (plan == null || plan.finalOutput().amount() <= amount)) {
				if (plan != null && !plan.simulation() && shrink(row, plan, room)) {
					return plan(service, level, source, row, key, amount);
				}
				if (plan != null && !plan.simulation() && PlanCheck.stillFits(grid, plan, source)
						&& service.submitJob(plan, null, null, false, source).successful()) {
					return true;
				}
				wait[row] = RETRY_PASSES;
				return false;
			}
		}
		if (underWay(service, key)) {
			return true;
		}
		if (wait[row] > 0) {
			wait[row]--;
			return false;
		}
		if (room <= 0 || service.getCraftingFor(key).stream().noneMatch(usable)) {
			return false;
		}
		return plan(service, level, source, row, key, amount);
	}

	private boolean plan(ICraftingService service, ServerLevel level, IActionSource source, int row, AEKey key,
			long amount) {
		planned[row] = key;
		plans[row] = service.beginCraftingCalculation(level, () -> source, key,
				most[row] > 0 ? Math.min(most[row], amount) : amount, CalculationStrategy.CRAFT_LESS);
		return true;
	}

	/** True when the plan is too big for every free CPU and a smaller one is worth asking for. */
	private boolean shrink(int row, ICraftingPlan plan, long room) {
		long amount = plan.finalOutput().amount();
		if (room <= 0 || plan.bytes() <= room || amount <= 1) {
			return false;
		}
		most[row] = com.fiw.synapse.Numbers.clamp((long) ((double) amount * room / plan.bytes()), 1, amount - 1);
		mostFor[row] = room;
		return true;
	}

	/**
	 * AE2 counts only what a job waits for right now as requested. A job still busy with the ingredients
	 * of {@code key} shows by what it makes in the end.
	 */
	private static boolean underWay(ICraftingService service, AEKey key) {
		return service.isRequesting(key) || service.getCpus().stream()
				.map(ICraftingCPU::getJobStatus)
				.anyMatch(job -> job != null && key.equals(job.crafting().what()));
	}

	private void forgetPlans() {
		for (int row = 0; row < plans.length; row++) {
			if (plans[row] != null) {
				plans[row].cancel(true);
				plans[row] = null;
			}
		}
	}

	/** What a finished calculation gave, or null when it was cancelled or broke. */
	@Nullable
	private static ICraftingPlan result(Future<ICraftingPlan> done) {
		try {
			return done.isCancelled() ? null : done.get();
		} catch (ExecutionException e) {
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}
}
