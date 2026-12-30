package com.fiw.synapse.bus;

import appeng.api.networking.security.IActionSource;
import appeng.api.config.SecurityPermissions;
import appeng.api.config.Actionable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.NavigableMap;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;

import appeng.api.storage.MEStorage;
import appeng.me.storage.NetworkStorage;

/**
 * The only code that reads AE2's storage internals. AE2 has no API for the
 * storage of one priority: the lists sit in the private field
 * {@code NetworkStorage.priorityInventory}, sorted from high to low priority, guarded by
 * {@code mountsInUse}, {@code isQueuedForRemoval} and {@code flushQueuedOperations}, and {@code diveList},
 * {@code surface} and {@code isPermissionDenied} keep loops and strangers out. At startup the AE2 version and fields
 * are checked; if any does not match, only priority bounds turn off, with one log line, and the
 * Rule buses work without them.
 */
public final class PriorityBounds {
	/** The AE2 line this was read from (12.9.12); the mod's dependency range pins the same line. */
	public static final String AE2_LINE = "12.9.";
	private static final String FIELD = "priorityInventory";
	private static final String IN_USE_FIELD = "mountsInUse";
	private static final String FLUSH_METHOD = "flushQueuedOperations";
	private static final String LEAVING_METHOD = "isQueuedForRemoval";
	private static final String DIVE_METHOD = "diveList";
	private static final String SURFACE_METHOD = "surface";
	private static final String DENIED_METHOD = "isPermissionDenied";

	private static Field field;
	private static Field inUseField;
	private static Method flushMethod;
	private static Method leavingMethod;
	private static Method diveMethod;
	private static Method surfaceMethod;
	private static Method deniedMethod;
	private static String problem = "not checked yet";

	private PriorityBounds() {
	}

	/** Checks the AE2 version and the fields. Call once at startup. */
	public static synchronized void init(String ae2Version) {
		field = null;
		inUseField = null;
		flushMethod = null;
		leavingMethod = null;
		diveMethod = null;
		surfaceMethod = null;
		deniedMethod = null;
		if (ae2Version == null || !ae2Version.startsWith(AE2_LINE)) {
			disable("AE2 " + ae2Version + " is not the " + AE2_LINE + "x line they were written for");
			return;
		}
		try {
			Field found = NetworkStorage.class.getDeclaredField(FIELD);
			if (!NavigableMap.class.isAssignableFrom(found.getType())) {
				disable("NetworkStorage." + FIELD + " is a " + found.getType().getName() + ", not a NavigableMap");
				return;
			}
			Field inUse = NetworkStorage.class.getDeclaredField(IN_USE_FIELD);
			if (inUse.getType() != boolean.class) {
				disable("NetworkStorage." + IN_USE_FIELD + " is not a boolean");
				return;
			}
			Method flush = NetworkStorage.class.getDeclaredMethod(FLUSH_METHOD);
			Method leaving = NetworkStorage.class.getDeclaredMethod(LEAVING_METHOD, MEStorage.class);
			if (leaving.getReturnType() != boolean.class) {
				disable("NetworkStorage." + LEAVING_METHOD + " does not answer yes or no");
				return;
			}
			Method dive = NetworkStorage.class.getDeclaredMethod(DIVE_METHOD, Actionable.class);
			Method surface = NetworkStorage.class.getDeclaredMethod(SURFACE_METHOD, Actionable.class);
			Method denied = NetworkStorage.class.getDeclaredMethod(DENIED_METHOD, IActionSource.class,
					SecurityPermissions.class);
			if (dive.getReturnType() != boolean.class || denied.getReturnType() != boolean.class) {
				disable("NetworkStorage." + DIVE_METHOD + " or " + DENIED_METHOD + " does not answer yes or no");
				return;
			}
			dive.setAccessible(true);
			surface.setAccessible(true);
			denied.setAccessible(true);
			found.setAccessible(true);
			inUse.setAccessible(true);
			flush.setAccessible(true);
			leaving.setAccessible(true);
			field = found;
			inUseField = inUse;
			flushMethod = flush;
			leavingMethod = leaving;
			diveMethod = dive;
			surfaceMethod = surface;
			deniedMethod = denied;
			problem = null;
		} catch (ReflectiveOperationException | RuntimeException e) {
			disable("NetworkStorage internals cannot be read: " + e);
		}
	}

	/** Leaves what {@link #exit} needs: a move that is under way must still release AE2's storage. */
	private static void disable(String why) {
		problem = why;
		field = null;
		leavingMethod = null;
		AppliedSynapse.LOGGER.warn("Priority bounds on the Rule buses are turned off: {}", why);
	}

	public static boolean available() {
		return field != null && FeatureToggleManager.isEnabled(FeatureId.PRIORITY_BOUNDS);
	}

	/** Why bounds are off, or null when they work. */
	public static String problem() {
		return problem;
	}

	/** Wraps {@code network} to only the priority groups inside the bound, or returns {@code network} if off. */
	public static MEStorage bounded(MEStorage network, int bound, boolean inserting) {
		return available() && network instanceof NetworkStorage storage
				? new BoundedStorage(storage, bound, inserting) : network;
	}

	/** Whether AE2's own Security Terminal keeps this source away from the network. */
	static boolean refuses(NetworkStorage parent, IActionSource source, SecurityPermissions permission) {
		Method denied = deniedMethod;
		if (denied == null) {
			return false;
		}
		try {
			return (boolean) denied.invoke(parent, source, permission);
		} catch (ReflectiveOperationException e) {
			disable("asking NetworkStorage." + DENIED_METHOD + " failed: " + e);
			return true;
		}
	}

	/** Marks the parent NetworkStorage in use so subnetwork loops cannot re-enter and bypass the bound. */
	static boolean enter(NetworkStorage parent, Actionable mode) {
		Field guard = inUseField;
		if (guard == null || parent == null) {
			return true;
		}
		try {
			if (guard.getBoolean(parent) || (boolean) diveMethod.invoke(parent, mode)) {
				return false;
			}
			guard.setBoolean(parent, true);
			return true;
		} catch (ReflectiveOperationException e) {
			disable("accessing NetworkStorage." + IN_USE_FIELD + " failed: " + e);
			return true;
		}
	}

	/** Releases the parent NetworkStorage guard and flushes any mounts queued during the call. */
	static void exit(NetworkStorage parent, Actionable mode) {
		Field guard = inUseField;
		Method flush = flushMethod;
		if (guard == null || parent == null) {
			return;
		}
		try {
			guard.setBoolean(parent, false);
			surfaceMethod.invoke(parent, mode);
			if (flush != null) {
				flush.invoke(parent);
			}
		} catch (ReflectiveOperationException e) {
			disable("releasing NetworkStorage." + IN_USE_FIELD + " failed: " + e);
		}
	}

	/**
	 * Whether {@code storage} left the network while the move that is running now was under way, for example
	 * because that move broke its drive. AE2 takes it off the lists only after the move, but its cells have
	 * already dropped: nothing may go in or come out any more.
	 */
	static boolean leaving(NetworkStorage parent, MEStorage storage) {
		Method check = leavingMethod;
		if (check == null) {
			return false;
		}
		try {
			return (boolean) check.invoke(parent, storage);
		} catch (ReflectiveOperationException e) {
			disable("asking NetworkStorage." + LEAVING_METHOD + " failed: " + e);
			return false;
		}
	}

	/**
	 * The network's storage groups inside a bound, in the order AE2 itself uses: for inserting,
	 * priority at or above the bound, highest first; for extracting, at or below it, lowest first.
	 * These are AE2's own lists, to be read only between {@link #enter} and {@link #exit}, while AE2 holds
	 * back changes to them. Empty when they cannot be read.
	 */
	@SuppressWarnings("unchecked")
	static Collection<List<MEStorage>> groups(NetworkStorage network, int bound, boolean inserting) {
		Field lists = field;
		if (lists == null) {
			return List.of();
		}
		try {
			// Sorted from high to low priority.
			var byPriority = (NavigableMap<Integer, List<MEStorage>>) lists.get(network);
			return (inserting ? byPriority : byPriority.descendingMap()).headMap(bound, true).values();
		} catch (ReflectiveOperationException | ClassCastException e) {
			disable("reading NetworkStorage." + FIELD + " failed: " + e);
			return List.of();
		}
	}
}
