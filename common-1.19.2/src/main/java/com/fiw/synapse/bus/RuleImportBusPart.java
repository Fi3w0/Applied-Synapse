package com.fiw.synapse.bus;

import com.fiw.synapse.PartAppearance;
import appeng.api.parts.IPartModel;
import java.util.Map;
import java.util.function.ObjLongConsumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.filter.KeyRuleFilter;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.core.settings.TickRates;

/**
 * ME Rule Import Bus: pulls what the Rule Filter allows out of the faced inventory into the
 * network. Unlike AE2's import bus it reads the whole inventory each operation, so a rule
 * such as "enchanted" can pick items from any slot. With a Regulator Card it leaves N of each
 * item in the inventory.
 */
public final class RuleImportBusPart extends RuleIOBusPart {
	private static final PartAppearance MODELS = PartAppearance.bus("import_bus");

	@Override
	public IPartModel getStaticModels() {
		return MODELS.select(isPowered(), isActive());
	}

	private final ScratchCounter scratch = new ScratchCounter();

	public RuleImportBusPart(IPartItem<?> partItem) {
		super(TickRates.ImportBus, partItem);
	}

	/** Inserts only into storage at or above the bound. */
	@Override
	public boolean boundIsMinimum() {
		return true;
	}

	@Override
	protected boolean moveStacks(IGrid grid) {
		KeyRuleFilter filter = installedFilter();
		if (filter == null) {
			return false;
		}
		// Listing only what can come out costs a trial extract for each slot. Only "leave N of it"
		// needs that; otherwise the pull itself tries, and just for what the rules allow.
		Map<AEKeyType, MEStorage> sources = openTarget(regulatorLimit() >= 0);
		MEStorage network = networkSide(grid);
		IEnergySource energy = grid.getEnergyService();
		int operations = getOperationsPerTick();
		boolean worked = false;
		for (MEStorage from : sources.values()) {
			if (operations <= 0 || !stillAttached() || !canDoBusWork() || hasHeldBack()) {
				return worked;
			}
			KeyCounter held = scratch.empty();
			from.getAvailableStacks(held);
			for (var entry : held) {
				if (operations <= 0 || !stillAttached() || !canDoBusWork() || hasHeldBack()) {
					return worked;
				}
				AEKey key = entry.getKey();
				if (!filter.allows(key)) {
					continue;
				}
				long perOperation = key.getAmountPerOperation();
				long perUnit = Math.max(1, key.getAmountPerUnit());
				long keep = regulatorAmount(key);
				long present = Saturated.wrapped(entry.getLongValue());
				long spare = keep < 0 ? present : present - keep;
				if (spare <= 0) {
					continue;
				}
				long moved = pull(from, network, energy, key, Math.min(spare, (long) operations * perOperation), source,
						this::holdBack);
				if (moved > 0) {
					BusEnergy.charge(energy, moved, perUnit);
					recordMove(key, moved);
					operations -= (int) Math.min(operations, Math.max(1, moved / perOperation));
					worked = true;
				}
			}
		}
		return worked;
	}

	/** What waits in front of the bus when the network takes none of it, or null while the bus can work. */
	@Nullable
	public AEKey refusedByNetwork() {
		return refusedByNetwork(null);
	}

	/** @param whole stands in for the storage of the whole network, for a bus without a priority bound */
	@Nullable
	public AEKey refusedByNetwork(@Nullable MEStorage whole) {
		KeyRuleFilter filter = installedFilter();
		if (filter == null || !getMainNode().isActive() || isSleeping() || !canDoBusWork()
				|| !FeatureToggleManager.isItemEnabled(getPartItem().asItem())) {
			return null;
		}
		Map<AEKeyType, MEStorage> sources = openTarget(true);
		if (sources.isEmpty()) {
			return null;
		}
		ImportRefusal.Spare spare = (key, present) -> {
			if (!filter.allows(key)) {
				return 0;
			}
			long keep = regulatorAmount(key);
			return keep < 0 ? present : present - keep;
		};
		MEStorage network = whole != null && !boundEnabled() ? whole : networkSide(getMainNode().getGrid());
		return ImportRefusal.find(sources.values(), network, () -> spare, source, scratch);
	}

	/**
	 * Moves up to {@code amount} of a key from the inventory into the network. What the network
	 * refuses after the real extract goes back; what the inventory will not take back (an
	 * output slot) is held by the bus.
	 */
	public static long pull(MEStorage from, MEStorage network, IEnergySource energy, AEKey key, long amount,
			IActionSource source, ObjLongConsumer<AEKey> holdBack) {
		if (amount <= 0) {
			return 0;
		}
		long wanted = com.fiw.synapse.Numbers.clamp(from.extract(key, amount, Actionable.SIMULATE, source), 0, amount);
		wanted = com.fiw.synapse.Numbers.clamp(StorageHelper.poweredInsert(energy, network, key, wanted, source, Actionable.SIMULATE),
				0, wanted);
		wanted = BusEnergy.limit(energy, wanted, key);
		if (wanted <= 0) {
			return 0;
		}
		long taken = com.fiw.synapse.Numbers.clamp(from.extract(key, wanted, Actionable.MODULATE, source), 0, wanted);
		if (taken <= 0) {
			return 0;
		}
		long stored = com.fiw.synapse.Numbers.clamp(StorageHelper.poweredInsert(energy, network, key, taken, source, Actionable.MODULATE),
				0, taken);
		if (stored < taken) {
			long rest = taken - stored;
			rest -= com.fiw.synapse.Numbers.clamp(from.insert(key, rest, Actionable.MODULATE, source), 0, rest);
			if (rest > 0) {
				holdBack.accept(key, rest);
			}
		}
		return stored;
	}

	@Override
	public void getBoxes(IPartCollisionHelper bch) {
		bch.addBox(6, 6, 11, 10, 10, 13);
		bch.addBox(5, 5, 13, 11, 11, 14);
		bch.addBox(4, 4, 14, 12, 12, 16);
	}
}
