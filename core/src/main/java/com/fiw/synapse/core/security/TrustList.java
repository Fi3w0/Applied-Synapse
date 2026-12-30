package com.fiw.synapse.core.security;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Who may use a guarded network: the owner and the players the owner trusts. Names are kept
 * for display only; players are matched by profile id.
 */
public final class TrustList {
	public static final int MAX_TRUSTED = 32;

	public enum AddResult {
		ADDED, ALREADY, OWNER, FULL
	}

	private final UUID owner;
	private String ownerName;
	private final Map<UUID, String> trusted = new LinkedHashMap<>();

	public TrustList(UUID owner, String ownerName) {
		this.owner = Objects.requireNonNull(owner);
		this.ownerName = Objects.requireNonNull(ownerName);
	}

	public UUID owner() {
		return owner;
	}

	public String ownerName() {
		return ownerName;
	}

	/** A player used the network: keeps the name of a member who changed it. True when it was another one. */
	public boolean seen(UUID player, String name) {
		if (owner.equals(player)) {
			boolean renamed = !ownerName.equals(name);
			ownerName = name;
			return renamed;
		}
		return trusted.containsKey(player) && !name.equals(trusted.put(player, name));
	}

	public boolean isOwner(UUID player) {
		return owner.equals(player);
	}

	/** The owner counts as trusted. */
	public boolean isTrusted(UUID player) {
		return owner.equals(player) || trusted.containsKey(player);
	}

	public AddResult add(UUID player, String name) {
		if (owner.equals(player)) {
			return AddResult.OWNER;
		}
		if (trusted.containsKey(player)) {
			trusted.put(player, name);
			return AddResult.ALREADY;
		}
		if (trusted.size() >= MAX_TRUSTED) {
			return AddResult.FULL;
		}
		trusted.put(player, name);
		return AddResult.ADDED;
	}

	public boolean remove(UUID player) {
		return trusted.remove(player) != null;
	}

	/** Trusted players in the order they were added, without the owner. */
	public Map<UUID, String> trusted() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(trusted));
	}
}
