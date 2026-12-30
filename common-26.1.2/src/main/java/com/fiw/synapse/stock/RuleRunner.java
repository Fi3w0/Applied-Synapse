package com.fiw.synapse.stock;

import java.util.Arrays;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.grid.RealStock;

import net.minecraft.server.level.ServerLevel;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;

/**
 * Runs the rules of one Stock Keeper in turn, each as a {@link RulePass}, and hands out the crafts they ask
 * for. Nothing is converted on the spot: every craft goes to AE2 or to the block's own crafter.
 */
final class RuleRunner {
	private final StockKeeperBlockEntity keeper;
	private final NetworkCrafting network = new NetworkCrafting();
	/** The row served first, so one rule cannot keep the built-in crafter to itself. */
	private int first;
	private final StockTrouble[] troubles = new StockTrouble[StockRules.SIZE];

	@Nullable
	private RealStock real;

	RuleRunner(StockKeeperBlockEntity keeper) {
		this.keeper = keeper;
		Arrays.fill(troubles, StockTrouble.NONE);
	}

	StockTrouble trouble(int row) {
		return troubles[row];
	}

	/** The rule changed: what was wrong with the old one says nothing about it. */
	void forget(int row) {
		troubles[row] = StockTrouble.NONE;
	}

	/** One pass over all rules, cut short when a rule's own move breaks the block. */
	void run(IGrid grid, ServerLevel level, IActionSource source) {
		int start = first;
		real = null;
		boolean anyCrafting = crafting(grid);
		for (int i = 0; i < StockRules.SIZE && !keeper.isRemoved(); i++) {
			int row = (start + i) % StockRules.SIZE;
			StockTrouble before = troubles[row];
			troubles[row] = StockTrouble.NONE;
			RulePass pass = RulePass.of(keeper, this, grid, level, source, row);
			if (pass != null) {
				troubles[row] = pass.run(before, anyCrafting);
			}
		}
	}

	/** What is really there, for this pass. Only rules that would take something away need it. */
	RealStock real(IGrid grid, IActionSource source) {
		if (real == null) {
			real = new RealStock(grid, source);
		}
		return real;
	}

	/** AE2 first; else one craft in the block, when it is idle and knows how. True when either has it in hand. */
	boolean dispatch(IGrid grid, ServerLevel level, IActionSource source, int row, AEKey output, long amount,
			Predicate<IPatternDetails> usable, Supplier<CraftStep> builtIn) {
		// Our own decompression patterns come back to a Stock Keeper, so they are no help here.
		Predicate<IPatternDetails> foreign = pattern -> !(pattern instanceof DecompressionPattern);
		if (network.take(grid, level, source, row, output, amount, foreign.and(usable))) {
			return true;
		}
		if (keeper.crafterBusy()) {
			return false;
		}
		CraftStep step = builtIn.get();
		if (step != null && keeper.begin(grid, source, step, row)) {
			first = (row + 1) % StockRules.SIZE;
			return true;
		}
		return false;
	}

	/**
	 * Unpacking waits while any crafting job runs: the public API does not say which job
	 * uses which item.
	 */
	private static boolean crafting(IGrid grid) {
		for (ICraftingCPU cpu : grid.getCraftingService().getCpus()) {
			if (cpu.isBusy()) {
				return true;
			}
		}
		return false;
	}
}
