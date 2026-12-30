package com.fiw.synapse.grid;

import java.util.List;

import org.jetbrains.annotations.Nullable;

/** The devices of one kind on a network, as the server last sent them to a screen. */
public interface DeviceList<E extends DeviceRow> {
	/** False while the network is out of reach or without power. The rows are empty then. */
	boolean online();

	List<E> entries();

	@Nullable
	default E find(@Nullable PartTarget target) {
		for (E entry : entries()) {
			if (entry.target().equals(target)) {
				return entry;
			}
		}
		return null;
	}

	default List<E> matching(String query) {
		return entries().stream().filter(entry -> entry.matches(query)).toList();
	}
}
