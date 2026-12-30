package com.fiw.synapse.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.security.NetworkDoor;
import com.fiw.synapse.security.NetworkGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.storage.NetworkStorage;

/**
 * Asks {@link NetworkDoor} about every move in or out of a guarded network. AE2 can add storage to a
 * network, but has no way to refuse a player, and wireless items of add-ons use it without a screen.
 */
@Mixin(NetworkStorage.class)
abstract class NetworkStorageMixin implements NetworkDoor.Guarded {
	/** Null until a Security Station joins the network. */
	@Unique
	@Nullable
	private NetworkGuard applied_synapse$guard;

	@Override
	public void applied_synapse$guard(NetworkGuard guard) {
		applied_synapse$guard = guard;
	}

	@WrapMethod(remap = false, method = "insert")
	private long applied_synapse$insert(AEKey what, long amount, Actionable mode, IActionSource source,
			Operation<Long> original) {
		return NetworkDoor.pass(applied_synapse$guard, LogEntry.Action.INSERT, what, mode, source,
				() -> original.call(what, amount, mode, source));
	}

	@WrapMethod(remap = false, method = "extract")
	private long applied_synapse$extract(AEKey what, long amount, Actionable mode, IActionSource source,
			Operation<Long> original) {
		return NetworkDoor.pass(applied_synapse$guard, LogEntry.Action.TAKE, what, mode, source,
				() -> original.call(what, amount, mode, source));
	}
}
