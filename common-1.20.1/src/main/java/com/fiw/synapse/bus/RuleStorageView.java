package com.fiw.synapse.bus;

import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.ObjLongConsumer;
import java.util.function.Supplier;

import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.filter.KeyRuleFilter;

import net.minecraft.network.chat.Component;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.me.storage.CompositeStorage;

/**
 * What a Rule Storage Bus mounts on the network: the faced inventory, limited to what the
 * Rule Filter allows, for inserting, extracting and listing alike (AE2's storage bus filters
 * extraction too by default). Allowed keys prefer this storage, so a partitioned chest fills
 * before the drives at the same priority. A Regulator Card stops inserting an item at N.
 */
final class RuleStorageView implements MEStorage {
	private final Supplier<KeyRuleFilter> filter;
	private final Supplier<MEStorage> inventory;
	private final Function<AEKeyType, MEStorage> live;
	private final Supplier<Component> name;
	private final LongSupplier regulator;
	private final ObjLongConsumer<AEKey> onMove;
	private final NetworkCount networkCount;
	private final ScratchCounter scratch = new ScratchCounter();
	private final AllowedList list = new AllowedList();
	private boolean inUse;

	RuleStorageView(Supplier<KeyRuleFilter> filter, Supplier<MEStorage> inventory,
			Function<AEKeyType, MEStorage> live, Supplier<Component> name, LongSupplier regulator,
			LongSupplier clock, ObjLongConsumer<AEKey> onMove) {
		this.filter = filter;
		this.inventory = inventory;
		this.live = live;
		this.name = name;
		this.regulator = regulator;
		this.networkCount = new NetworkCount(clock);
		this.onMove = onMove;
	}

	/** The bus found other contents in front of it. Moves through this view are noticed here. */
	void contentsChanged() {
		list.changed();
	}

	/** How many times the rules went over the whole list (for tests and diagnostics). */
	long listsBuilt() {
		return list.builtCount();
	}

	private MEStorage allowed(AEKey key) {
		KeyRuleFilter rules = filter.get();
		return rules != null && rules.allows(key) ? inventory.get() : null;
	}

	@Override
	public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
		return allowed(what) != null;
	}

	/** The inventory for a move of this key, or null when there is nothing to move or a move is under way. */
	private MEStorage openFor(AEKey what, long amount) {
		return amount <= 0 || inUse ? null : allowed(what);
	}

	@Override
	public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
		MEStorage target = openFor(what, amount);
		if (target == null) {
			return 0;
		}
		inUse = true;
		try {
			long room = Math.min(amount, roomBelowLimit(what, target, source));
			long moved = room <= 0 ? 0 : moved(what, target.insert(what, room, mode, source), room, mode);
			if (moved > 0 && mode == Actionable.MODULATE) {
				networkCount.added(what, moved);
			}
			return moved;
		} finally {
			inUse = false;
		}
	}

	@Override
	public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
		MEStorage target = openFor(what, amount);
		if (target == null) {
			return 0;
		}
		inUse = true;
		try {
			return moved(what, target.extract(what, amount, mode, source), amount, mode);
		} finally {
			inUse = false;
		}
	}

	private long moved(AEKey what, long answer, long asked, Actionable mode) {
		long moved = com.fiw.synapse.Numbers.clamp(answer, 0, asked);
		if (mode == Actionable.MODULATE) {
			list.changed();
		}
		if (moved > 0 && mode == Actionable.MODULATE) {
			onMove.accept(what, moved);
		}
		return moved;
	}

	/** How much the Regulator Card still lets in. */
	private long roomBelowLimit(AEKey what, MEStorage target, IActionSource source) {
		long limit = regulator.getAsLong();
		if (limit <= 0) {
			return limit < 0 ? Long.MAX_VALUE : 0;
		}
		// The live inventory and not CompositeStorage's list from the start of the tick, so what others put in
		// since then counts too.
		MEStorage now = live.apply(what.getType());
		MEStorage counted = now != null ? now : target;
		long cap = RuleIOBusPart.scaleByUnit(limit, what);
		// Full is the usual state, and one key is cheap to ask for. The list is only needed to count
		// what cannot be taken out too. A network has no live inventory, and its list is a long one.
		long available = counted.extract(what, cap, Actionable.SIMULATE, source);
		if (available >= cap) {
			return 0;
		}
		if (now == null) {
			return cap - networkCount.of(what, target, Math.max(0, available));
		}
		KeyCounter held = scratch.empty();
		counted.getAvailableStacks(held);
		return cap - Saturated.wrapped(held.get(what));
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		if (inUse) {
			return;
		}
		KeyRuleFilter rules = filter.get();
		MEStorage target = inventory.get();
		if (rules == null || target == null) {
			return;
		}
		inUse = true;
		try {
			if (target instanceof CompositeStorage) {
				list.addKept(target, rules, out);
			} else {
				list.addNow(target, rules, out);
			}
		} finally {
			inUse = false;
		}
	}

	@Override
	public Component getDescription() {
		return name.get();
	}
}
