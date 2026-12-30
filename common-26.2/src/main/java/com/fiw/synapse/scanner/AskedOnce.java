package com.fiw.synapse.scanner;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.network.chat.Component;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;

/**
 * A network as one scan sees it. Trying to insert goes through all of its storage, and with a full network every
 * import bus tries every item in front of it, so what was refused once is not tried again. Nothing moves during
 * a scan. Only for trying: a real insert is refused.
 */
final class AskedOnce implements MEStorage {
	private final MEStorage network;
	/** The amount that was refused; another amount is asked for anew. */
	private final Map<AEKey, Long> refused = new HashMap<>();

	AskedOnce(MEStorage network) {
		this.network = network;
	}

	@Override
	public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
		if (mode != Actionable.SIMULATE) {
			return 0;
		}
		Long before = refused.get(what);
		if (before != null && before == amount) {
			return 0;
		}
		long taken = network.insert(what, amount, mode, source);
		if (taken <= 0) {
			refused.put(what, amount);
		}
		return taken;
	}

	@Override
	public Component getDescription() {
		return network.getDescription();
	}
}
