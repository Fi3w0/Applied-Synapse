package com.fiw.synapse.security;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.security.LogEntry;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/**
 * The storage view of a terminal screen, with every real take and insert by a player passed to
 * {@link AccessRecorder}. AE2's terminal menus and recipe transfer get this instead of
 * the real storage (see {@code MEStorageMenuMixin}, {@code CraftingTermMenuMixin} and
 * {@code FillCraftingGridMixin}); everything else is handed straight through.
 */
public final class LoggedStorage implements MEStorage {
	private final MEStorage delegate;
	private final Object host;

	private LoggedStorage(MEStorage delegate, Object host) {
		this.delegate = delegate;
		this.host = host;
	}

	/** The storage with its log, or null for a host without one. */
	@Nullable
	public static MEStorage of(@Nullable MEStorage storage, Object host) {
		return storage == null ? null : new LoggedStorage(storage, host);
	}

	/** Whether {@code logged} is the log around {@code storage}. */
	public static boolean logs(@Nullable MEStorage logged, @Nullable MEStorage storage) {
		return logged instanceof LoggedStorage log && log.delegate == storage;
	}

	@Override
	public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
		return delegate.isPreferredStorageFor(what, source);
	}

	@Override
	public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
		long inserted = delegate.insert(what, amount, mode, source);
		record(LogEntry.Action.INSERT, what, inserted, mode, source);
		return inserted;
	}

	@Override
	public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
		long extracted = delegate.extract(what, amount, mode, source);
		record(LogEntry.Action.TAKE, what, extracted, mode, source);
		return extracted;
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		delegate.getAvailableStacks(out);
	}

	@Override
	public KeyCounter getAvailableStacks() {
		return delegate.getAvailableStacks();
	}

	@Override
	public Component getDescription() {
		return delegate.getDescription();
	}

	private void record(LogEntry.Action action, AEKey what, long amount, Actionable mode, IActionSource source) {
		if (mode != Actionable.MODULATE || amount <= 0 || !(host instanceof IActionHost actionHost)) {
			return;
		}
		if (source.player().orElse(null) instanceof ServerPlayer player) {
			AccessRecorder.moved(actionHost.getActionableNode(), host, player, action, new GenericStack(what, amount));
		}
	}
}
