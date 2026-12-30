package com.fiw.synapse.bus;

import com.fiw.synapse.PartAppearance;
import appeng.api.parts.IPartModel;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ObjLongConsumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.core.ScanWindow;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.grid.NetworkList;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;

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
 * ME Rule Export Bus: sends what the Rule Filter allows from the network into the faced
 * inventory. It has no item slots, so each operation tests the network's stored keys against
 * the rules: at most the server's scan limit, with answers remembered per key.
 * With a Regulator Card it stops sending an item once the inventory holds N of it.
 */
public final class RuleExportBusPart extends RuleIOBusPart {
	private static final PartAppearance MODELS = PartAppearance.bus("export_bus");

	@Override
	public IPartModel getStaticModels() {
		return MODELS.select(isPowered(), isActive());
	}

	/** On a network with more types than one look covers it looks for the next types at least this often. */
	private static final int ROTATE_TICKS = 20;
	/** How old the network's list may be, so many idle buses do not each have AE2 make it again. */
	private static final int LIST_AGE = 10;
	private final Refusals refusals = new Refusals();
	private final List<AEKey> candidateScratch = new ArrayList<>();
	/** What the last operation sent. */
	private final List<AEKey> recent = new ArrayList<>();
	private final Set<AEKey> sent = new LinkedHashSet<>();
	private long listedAt;
	private final ScanWindow window = new ScanWindow();
	private final AllowedKinds allowed = new AllowedKinds();
	/** The next operation is the first one after a rest, which may be the only one, as on a redstone pulse. */
	private boolean rested = true;
	private long networkScans;

	/** Number of network storage candidate scans performed (for tests and diagnostics). */
	public long networkScanCount() {
		return networkScans;
	}

	/** Number of times the rules went over every kind on the network (for tests and diagnostics). */
	public long ruleScanCount() {
		return allowed.builtCount();
	}

	public RuleExportBusPart(IPartItem<?> partItem) {
		super(TickRates.ExportBus, partItem);
	}

	/** Extracts only from storage at or below the bound. */
	@Override
	public boolean boundIsMinimum() {
		return false;
	}

	@Override
	protected boolean isSleeping() {
		boolean sleeping = super.isSleeping();
		rested |= sleeping;
		return sleeping;
	}

	@Override
	protected boolean moveStacks(IGrid grid) {
		KeyRuleFilter filter = installedFilter();
		long regLimit = regulatorLimit();
		if (filter == null || regLimit == 0) {
			return false;
		}
		Map<AEKeyType, MEStorage> targets = openTarget(false);
		if (targets.isEmpty()) {
			return false;
		}
		MEStorage network = networkSide(grid);
		int operations = getOperationsPerTick();
		boolean regulated = regLimit >= 0;
		long now = getLevel().getGameTime();
		KeyCounter held = refusals.begin(targets.values(), now, regulated);
		sent.clear();
		int left = operations;
		try {
			// Reading the network's list costs AE2 a walk over all of its storage once a tick. A bus at
			// work mostly sends the same again, so that is tried first and often is enough.
			if (!recent.isEmpty() && !(window.rotates() && (now - listedAt >= ROTATE_TICKS || now < listedAt))) {
				for (AEKey key : recent) {
					if (targets.containsKey(key.getType()) && !refusals.contains(key) && filter.allows(key)) {
						candidateScratch.add(key);
					}
				}
				left = send(grid, targets, network, regulated ? held : null, left);
			}
			if (canGoOn(left)) {
				listedAt = now;
				collectCandidates(grid, filter, targets, regulated ? held : null, candidateScratch);
				// Those had their turn, and what the inventory holds of them was counted before it.
				candidateScratch.removeAll(sent);
				left = send(grid, targets, network, regulated ? held : null, left);
			}
			return !sent.isEmpty();
		} finally {
			candidateScratch.clear();
			recent.clear();
			recent.addAll(sent);
		}
	}

	private boolean canGoOn(int operations) {
		return operations > 0 && stillAttached() && canDoBusWork() && !hasHeldBack();
	}

	/** Sends the candidates in turn and returns the operations left. */
	private int send(IGrid grid, Map<AEKeyType, MEStorage> targets, MEStorage network, @Nullable KeyCounter held,
			int operations) {
		MEStorage fullNetwork = grid.getStorageService().getInventory();
		IEnergySource energy = grid.getEnergyService();
		for (AEKey key : candidateScratch) {
			if (!canGoOn(operations)) {
				break;
			}
			MEStorage out = targets.get(key.getType());
			long perOperation = key.getAmountPerOperation();
			long room = (long) operations * perOperation;
			if (held != null) {
				room = Math.min(room, regulatorAmount(key) - Saturated.wrapped(held.get(key)));
				if (room <= 0) {
					continue;
				}
			}
			if (out.insert(key, room, Actionable.SIMULATE, source) <= 0) {
				refusals.add(key, targets.values());
				continue;
			}
			long moved = push(network, fullNetwork, out, energy, key, room, source, this::holdBack);
			if (moved > 0) {
				BusEnergy.charge(energy, moved, Math.max(1, key.getAmountPerUnit()));
				recordMove(key, moved);
				operations -= (int) Math.min(operations, Math.max(1, moved / perOperation));
				sent.add(key);
			} else if (out.insert(key, room, Actionable.SIMULATE, source) <= 0) {
				refusals.add(key, targets.values());
			}
		}
		return operations;
	}

	/**
	 * Moves up to {@code amount} of a key from the network into the target inventory. Anything
	 * the target refuses after the real extract returns to the network, or is held by the bus
	 * if the network is also full.
	 */
	public static long push(MEStorage network, MEStorage fallback, MEStorage out, IEnergySource energy, AEKey key,
			long amount, IActionSource source, ObjLongConsumer<AEKey> holdBack) {
		if (amount <= 0) {
			return 0;
		}
		long wanted = com.fiw.synapse.Numbers.clamp(out.insert(key, amount, Actionable.SIMULATE, source), 0, amount);
		wanted = BusEnergy.limit(energy, wanted, key);
		// A cauldron takes a bucket or nothing: with less to give, it is asked again for that.
		long there = wanted <= 0 ? 0 : network.extract(key, wanted, Actionable.SIMULATE, source);
		if (there > 0 && there < amount) {
			wanted = Math.min(there, out.insert(key, there, Actionable.SIMULATE, source));
		}
		if (wanted <= 0) {
			return 0;
		}
		long taken = com.fiw.synapse.Numbers.clamp(StorageHelper.poweredExtraction(energy, network, key, wanted, source), 0, wanted);
		if (taken <= 0) {
			return 0;
		}
		long sent = com.fiw.synapse.Numbers.clamp(out.insert(key, taken, Actionable.MODULATE, source), 0, taken);
		if (sent < taken) {
			long rest = taken - sent;
			rest -= com.fiw.synapse.Numbers.clamp(StorageHelper.poweredInsert(energy, network, key, rest, source), 0, rest);
			if (rest > 0) {
				rest -= com.fiw.synapse.Numbers.clamp(fallback.insert(key, rest, Actionable.MODULATE, source), 0, rest);
			}
			if (rest > 0) {
				holdBack.accept(key, rest);
			}
		}
		return sent;
	}

	/**
	 * Allowed stored keys the target takes a type of and did not just refuse, copied into
	 * {@code keys} so storage changes cannot upset the loop. On networks with more types than the
	 * scan limit, each operation starts where the last one stopped, so every type gets its turn.
	 */
	private void collectCandidates(IGrid grid, KeyRuleFilter filter, Map<AEKeyType, MEStorage> targets,
			@Nullable KeyCounter held, List<AEKey> keys) {
		keys.clear();
		networkScans++;
		KeyCounter stored = NetworkList.of(grid, getLevel().getGameTime(), rested ? 0 : LIST_AGE);
		rested = false;
		List<AEKey> kinds = NetworkList.kinds(grid);
		int limit = BusContent.settings.get().scanLimit();
		window.move(kinds.size(), limit);
		if (!window.rotates()) {
			for (AEKey key : allowed.of(grid, stored, filter)) {
				if (isCandidate(key, targets, held)) {
					keys.add(key);
				}
			}
			return;
		}
		for (int i = 0; i < limit; i++) {
			AEKey key = kinds.get(window.entry(i));
			if (isCandidate(key, targets, held) && filter.allows(key)) {
				keys.add(key);
			}
		}
	}

	private boolean isCandidate(AEKey key, Map<AEKeyType, MEStorage> targets, @Nullable KeyCounter held) {
		return targets.containsKey(key.getType()) && !refusals.contains(key)
				&& (held == null || regulatorAmount(key) - Saturated.wrapped(held.get(key)) > 0);
	}

	@Override
	public void onNeighborChanged(BlockGetter level, BlockPos pos, BlockPos neighbor) {
		super.onNeighborChanged(level, pos, neighbor);
		refusals.clear();
	}

	@Override
	public void getBoxes(IPartCollisionHelper bch) {
		bch.addBox(4, 4, 12, 12, 12, 14);
		bch.addBox(5, 5, 14, 11, 11, 15);
		bch.addBox(6, 6, 15, 10, 10, 16);
		bch.addBox(6, 6, 11, 10, 10, 12);
	}
}
