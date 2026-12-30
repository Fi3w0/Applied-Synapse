package com.fiw.synapse.bus;

import appeng.api.config.SecurityPermissions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.network.chat.Component;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.me.storage.NetworkStorage;

/**
 * Part of the network's storage: the priority groups inside a bound, used the way AE2's
 * NetworkStorage uses all of them. Inserting gives storage that prefers the key the first
 * chance in each group, then the rest. Guards re-entry into the parent NetworkStorage and
 * clamps faulty storage return counts so nothing is duplicated or bypassed across loops. Like AE2 it
 * looks at the mounted storage anew for each move and passes over what leaves during one.
 */
final class BoundedStorage implements MEStorage {
	private final NetworkStorage parent;
	private final int bound;
	private final boolean inserting;

	BoundedStorage(NetworkStorage parent, int bound, boolean inserting) {
		this.parent = parent;
		this.bound = bound;
		this.inserting = inserting;
	}

	private Collection<List<MEStorage>> groups() {
		return PriorityBounds.groups(parent, bound, inserting);
	}

	@Override
	public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
		if (amount <= 0 || PriorityBounds.refuses(parent, source, SecurityPermissions.INJECT)
				|| !PriorityBounds.enter(parent, mode)) {
			return 0;
		}
		try {
			long left = amount;
			for (List<MEStorage> group : groups()) {
				if (group.size() == 1) {
					if (left <= 0) {
						return amount;
					}
					left -= insert(group.get(0), what, left, mode, source);
					continue;
				}
				List<MEStorage> second = null;
				for (MEStorage storage : group) {
					if (left <= 0) {
						return amount;
					}
					if (storage.isPreferredStorageFor(what, source)) {
						left -= insert(storage, what, left, mode, source);
					} else {
						if (second == null) {
							second = new ArrayList<>(group.size());
						}
						second.add(storage);
					}
				}
				if (second != null) {
					for (MEStorage storage : second) {
						if (left <= 0) {
							return amount;
						}
						left -= insert(storage, what, left, mode, source);
					}
				}
			}
			return amount - left;
		} finally {
			PriorityBounds.exit(parent, mode);
		}
	}

	private long insert(MEStorage storage, AEKey what, long left, Actionable mode, IActionSource source) {
		return PriorityBounds.leaving(parent, storage) ? 0
				: com.fiw.synapse.Numbers.clamp(storage.insert(what, left, mode, source), 0, left);
	}

	@Override
	public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
		if (amount <= 0 || PriorityBounds.refuses(parent, source, SecurityPermissions.EXTRACT)
				|| !PriorityBounds.enter(parent, mode)) {
			return 0;
		}
		try {
			long taken = 0;
			for (List<MEStorage> group : groups()) {
				for (MEStorage storage : group) {
					if (taken >= amount) {
						return taken;
					}
					if (PriorityBounds.leaving(parent, storage)) {
						continue;
					}
					long room = amount - taken;
					taken += com.fiw.synapse.Numbers.clamp(storage.extract(what, room, mode, source), 0, room);
				}
			}
			return taken;
		} finally {
			PriorityBounds.exit(parent, mode);
		}
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		if (!PriorityBounds.enter(parent, Actionable.SIMULATE)) {
			return;
		}
		try {
			for (List<MEStorage> group : groups()) {
				for (MEStorage storage : group) {
					storage.getAvailableStacks(out);
				}
			}
		} finally {
			PriorityBounds.exit(parent, Actionable.SIMULATE);
		}
	}

	@Override
	public Component getDescription() {
		return Component.translatable("gui.applied_synapse.rule_bus.bounded");
	}
}
