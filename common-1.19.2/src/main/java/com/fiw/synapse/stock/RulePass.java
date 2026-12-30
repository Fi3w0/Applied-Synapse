package com.fiw.synapse.stock;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.core.StockKeeperMath;
import com.fiw.synapse.core.StockLimits;

import net.minecraft.server.level.ServerLevel;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;

/**
 * One look at one rule: the maximum first, then one craft at most, to refill, to compress or to make more.
 * For fluids, target, margin and maximum count whole buckets (1,000 mB per unit).
 */
final class RulePass {
	private static final long MAX_EXPORT = 4096;
	/** Most crafts asked of AE2 in one request. */
	private static final long MAX_REQUEST = 4096;

	private final StockKeeperBlockEntity keeper;
	private final RuleRunner runner;
	private final IGrid grid;
	private final ServerLevel level;
	private final IActionSource source;
	private final MEStorage storage;
	private final int row;
	private final AEKey key;
	/** The compressed form of the rule's item, or null when it has none. */
	@Nullable
	private final DecompressionData form;
	private final RuleOptions options;
	private final long unit;
	private final long target;
	/** What the network has of the item itself. */
	private long loose;
	/** What it has of the compressed form; negative until someone needs to know, or while it cannot be counted. */
	private long blocks = -1;

	private RulePass(StockKeeperBlockEntity keeper, RuleRunner runner, IGrid grid, ServerLevel level,
			IActionSource source, int row, AEKey key) {
		this.keeper = keeper;
		this.runner = runner;
		this.grid = grid;
		this.level = level;
		this.source = source;
		this.row = row;
		this.key = key;
		storage = grid.getStorageService().getInventory();
		form = keeper.form(row);
		options = keeper.rules().options(row);
		unit = Math.max(1, key.getAmountPerUnit());
		target = Saturated.times(keeper.rules().target(row), unit);
	}

	/** Null for a row without a rule, or with one that has nothing to do. */
	@Nullable
	static RulePass of(StockKeeperBlockEntity keeper, RuleRunner runner, IGrid grid, ServerLevel level,
			IActionSource source, int row) {
		AEKey key = keeper.rules().key(row);
		RuleOptions options = keeper.rules().options(row);
		if (key == null || keeper.form(row) == null && options.max() <= 0 && !options.craft()) {
			return null;
		}
		return new RulePass(keeper, runner, grid, level, source, row, key);
	}

	/**
	 * @param before what was wrong the last time
	 * @return what keeps the rule from working now
	 */
	StockTrouble run(StockTrouble before, boolean anyCrafting) {
		// A total that wrapped is no amount to act on: what a rule deletes does not come back.
		loose = count(key);
		if (loose < 0) {
			return StockTrouble.NONE;
		}
		StockTrouble trouble = options.max() > 0 ? trim() : StockTrouble.NONE;
		if (form != null && (options.refill() && !anyCrafting && refill() || compress())) {
			return trouble;
		}
		return options.craft() ? craft(before, trouble) : trouble;
	}

	/** Takes out what is above the maximum. */
	private StockTrouble trim() {
		blocks = form == null ? 0 : count(form.compressed());
		if (blocks < 0) {
			// The same for the compressed form: as long as nobody can count it, the maximum waits.
			return StockTrouble.NONE;
		}
		long floor = Saturated.add(target, Saturated.times(StockContent.settings.get().margin(), unit));
		StockLimits.Excess excess = StockLimits.excess(loose, blocks, form == null ? 1 : form.ratio(),
				Saturated.times(options.max(), unit), floor);
		if (excess.loose() > 0 || excess.blocks() > 0) {
			// What goes does not come back, so from here on only what must be there counts.
			loose = least(key, loose);
			blocks = form == null ? 0 : least(form.compressed(), blocks);
			excess = StockLimits.excess(loose, blocks, form == null ? 1 : form.ratio(),
					Saturated.times(options.max(), unit), floor);
			if (excess.loose() <= 0 && excess.blocks() <= 0) {
				return StockTrouble.COUNTED_TWICE;
			}
		}
		long removed = remove(key, excess.loose(), Saturated.times(MAX_EXPORT, unit));
		loose = Math.max(0, loose - Math.max(0, removed));
		if (form != null) {
			long removedBlocks = remove(form.compressed(), excess.blocks(), MAX_EXPORT);
			blocks = Math.max(0, blocks - Math.max(0, removedBlocks));
			removed += removedBlocks;
		}
		return removed == 0 && !options.voidExtra() && (excess.loose() > 0 || excess.blocks() > 0)
				? StockTrouble.NO_INVENTORY : StockTrouble.NONE;
	}

	private long least(AEKey what, long seen) {
		return runner.real(grid, source).least(what, seen, true);
	}

	/** Unpacks compressed items while the item itself is short. False when there is nothing to unpack. */
	private boolean refill() {
		long crafts = StockLimits.refillCrafts(soon(), target, blocks(), form.ratio());
		if (crafts <= 0) {
			return false;
		}
		runner.dispatch(grid, level, source, row, form.loose(), Math.min(crafts, MAX_REQUEST) * form.ratio(),
				uses(form.compressed()), () -> CraftStep.uncompress(form));
		return true;
	}

	/** Packs what is above the target. False when there is not enough of it. */
	private boolean compress() {
		long margin = StockContent.settings.get().margin();
		if (StockKeeperMath.compressCount(loose, target, margin, form.ratio()) <= 0) {
			return false;
		}
		loose = least(key, loose);
		long crafts = StockKeeperMath.compressCount(loose, target, margin, form.ratio());
		if (crafts <= 0) {
			return false;
		}
		runner.dispatch(grid, level, source, row, form.compressed(), Math.min(crafts, MAX_REQUEST), uses(form.loose()),
				() -> CraftStep.compress(form));
		return true;
	}

	/** Makes what is missing from other items. */
	private StockTrouble craft(StockTrouble before, StockTrouble now) {
		long packed = form == null ? 0 : Saturated.add(blocks(), keeper.coming(form.compressed()));
		long missing = StockLimits.shortfall(soon(), packed, form == null ? 1 : form.ratio(), target);
		if (missing <= 0) {
			return now;
		}
		boolean busy = keeper.crafterBusy();
		if (runner.dispatch(grid, level, source, row, key, missing, pattern -> true, this::firstStep)) {
			return StockTrouble.NONE;
		}
		// While the crafter works for another rule nobody knows whether this one could be served.
		return busy ? before : hasPattern() ? StockTrouble.CANNOT_CRAFT : StockTrouble.NO_PATTERN;
	}

	/** The item itself with what is being made of it. */
	private long soon() {
		return Saturated.add(loose, keeper.coming(key));
	}

	private long blocks() {
		if (blocks < 0) {
			blocks = Saturated.wrapped(count(form.compressed()));
		}
		return blocks;
	}

	/** Our own unpacking patterns do not count: they make nothing new. */
	private boolean hasPattern() {
		return grid.getCraftingService().getCraftingFor(key).stream()
				.anyMatch(pattern -> !(pattern instanceof DecompressionPattern));
	}

	private static Predicate<IPatternDetails> uses(AEKey ingredient) {
		return pattern -> Arrays.stream(pattern.getInputs())
				.anyMatch(input -> Arrays.stream(input.getPossibleInputs())
						.anyMatch(stack -> stack.what().equals(ingredient)));
	}

	/** The first pattern of the network whose ingredients are there. */
	@Nullable
	private CraftStep firstStep() {
		ToLongFunction<AEKey> available = ingredient -> Saturated.wrapped(count(ingredient));
		return grid.getCraftingService().getCraftingFor(key).stream()
				.map(pattern -> CraftStep.of(pattern, level, available))
				.filter(Objects::nonNull)
				.findFirst()
				.orElse(null);
	}

	/** Negative when the storages together hold more than a long can count. */
	private long count(AEKey what) {
		return storage.extract(what, Long.MAX_VALUE, Actionable.SIMULATE, source);
	}

	/** Voids, or moves into the neighbours. Returns the amount that left the storage. */
	private long remove(AEKey what, long amount, long exportCap) {
		if (amount <= 0) {
			return 0;
		}
		if (options.voidExtra()) {
			return storage.extract(what, amount, Actionable.MODULATE, source);
		}
		// Asked first: what only gives and takes nothing back could not have the rest returned to it.
		long wanted = Math.min(amount, exportCap);
		long room = com.fiw.synapse.Numbers.clamp(export(what, wanted, Actionable.SIMULATE), 0, wanted);
		if (room <= 0) {
			return 0;
		}
		long taken = com.fiw.synapse.Numbers.clamp(storage.extract(what, room, Actionable.MODULATE, source), 0, room);
		if (taken <= 0) {
			return 0;
		}
		long exported = com.fiw.synapse.Numbers.clamp(export(what, taken, Actionable.MODULATE), 0, taken);
		long rest = taken - exported;
		if (rest > 0) {
			long returned = com.fiw.synapse.Numbers.clamp(storage.insert(what, rest, Actionable.MODULATE, source), 0, rest);
			keeper.store().add(what, rest - returned);
		}
		return exported;
	}

	private long export(AEKey what, long amount, Actionable mode) {
		return StockContent.exporter.export(level, keeper.getBlockPos(), what, amount, mode);
	}
}
