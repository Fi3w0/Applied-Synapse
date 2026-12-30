package com.fiw.synapse.core.security;

import java.util.Objects;
import java.util.UUID;

import com.fiw.synapse.core.Saturated;

/**
 * One line of the access log: a player took, put in or asked to craft an amount of something.
 *
 * @param <K>     what was moved (an item or fluid)
 * @param time    when, in milliseconds since the epoch; for merged lines, the latest action
 * @param amount  in the key's own unit (items, or droplets for fluids)
 * @param craftId the crafting job, for {@link Action#CRAFT} lines only, else null
 */
public record LogEntry<K>(long time, UUID player, String playerName, Action action, K key, long amount,
		CraftState state, UUID craftId) {

	public enum Action {
		TAKE, INSERT, CRAFT
	}

	/** Only crafting lines change state: requested, then finished or cancelled. */
	public enum CraftState {
		NONE, REQUESTED, FINISHED, CANCELLED
	}

	public LogEntry {
		Objects.requireNonNull(player);
		Objects.requireNonNull(playerName);
		Objects.requireNonNull(action);
		Objects.requireNonNull(key);
		Objects.requireNonNull(state);
	}

	public static <K> LogEntry<K> move(long time, UUID player, String playerName, Action action, K key,
			long amount) {
		return new LogEntry<>(time, player, playerName, action, key, amount, CraftState.NONE, null);
	}

	public static <K> LogEntry<K> craft(long time, UUID player, String playerName, K key, long amount,
			UUID craftId) {
		return new LogEntry<>(time, player, playerName, Action.CRAFT, key, amount, CraftState.REQUESTED,
				Objects.requireNonNull(craftId));
	}

	LogEntry<K> plus(long more, long now) {
		return new LogEntry<>(now, player, playerName, action, key, Saturated.add(amount, more), state, craftId);
	}

	LogEntry<K> withState(CraftState newState) {
		return new LogEntry<>(time, player, playerName, action, key, amount, newState, craftId);
	}

	/** Same player moving the same thing the same way: such lines merge. */
	boolean mergesWith(LogEntry<K> other) {
		return action != Action.CRAFT && action == other.action && player.equals(other.player)
				&& key.equals(other.key);
	}
}
