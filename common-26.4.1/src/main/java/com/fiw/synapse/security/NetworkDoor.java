package com.fiw.synapse.security;

import java.util.function.LongSupplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.LogEntry;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.parts.reporting.ConversionMonitorPart;

/**
 * The guard on a network's storage itself, for whatever moves items in a player's name without a
 * screen that {@link MenuGuard} could close: the magnet, restock and import cards of wireless
 * terminals, armor that feeds its wearer, a stack dropped on a terminal in the inventory. Those also
 * reach the access log here; what goes through a terminal's screen is logged by {@link LoggedStorage}.
 */
public final class NetworkDoor {
	/** A network storage that can be guarded (see {@code NetworkStorageMixin}). */
	public interface Guarded {
		void applied_synapse$guard(NetworkGuard guard);
	}

	/** How many network storages are at work inside each other. Networks only move items on the server thread. */
	private static int depth;

	private NetworkDoor() {
	}

	/** Puts the guard on the storage of its network. */
	static void watch(MEStorage storage, NetworkGuard guard) {
		if (storage instanceof Guarded guarded) {
			guarded.applied_synapse$guard(guard);
		}
	}

	/**
	 * Runs one move, or refuses it. Only the network the player acts on is asked: one behind it, reached
	 * through a storage bus on its interface, was opened to the first by whoever built that.
	 */
	public static long pass(@Nullable NetworkGuard guard, LogEntry.Action action, AEKey what, Actionable mode,
			IActionSource source, LongSupplier move) {
		Player player = guard == null || depth > 0 ? null : source.player().orElse(null);
		if (player != null && !mayMove(guard, player, source)) {
			return 0;
		}
		long moved;
		depth++;
		try {
			moved = move.getAsLong();
		} finally {
			depth--;
		}
		if (player instanceof ServerPlayer mover && mode == Actionable.MODULATE && moved > 0 && guard.isGuarded()
				&& withoutScreen(source)) {
			AccessRecorder.moved(guard.station().node().getNode(), source.machine().orElse(null), mover, action,
					new GenericStack(what, moved));
		}
		return moved;
	}

	private static boolean mayMove(NetworkGuard guard, Player player, IActionSource source) {
		return guard.mayUse(player.getUUID())
				|| !guard.isLockdown() && source.machine().orElse(null) instanceof CommunityTerminalPart;
	}

	/** Screens name the device they belong to. A Conversion Monitor does too, but has no screen. */
	private static boolean withoutScreen(IActionSource source) {
		IActionHost machine = source.machine().orElse(null);
		return machine == null || machine instanceof ConversionMonitorPart;
	}
}
