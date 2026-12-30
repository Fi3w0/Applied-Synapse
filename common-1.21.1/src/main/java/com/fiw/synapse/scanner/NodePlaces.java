package com.fiw.synapse.scanner;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.grid.GridParts;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGridNode;

/**
 * Where the nodes of a network are, in the order AE2 lists them. That order stays while no device comes or
 * goes, so a scan mostly finds each place where the last scan did, and need not make or sort in anything.
 */
final class NodePlaces {
	private final List<GlobalPos> places = new ArrayList<>();
	private int next;
	/** Kept until a scan ends, so one that broke off half way still counts. */
	private boolean changed;

	/** Begins a scan. */
	void start() {
		next = 0;
	}

	/** The block the next node of this scan sits in, or null for a node with no place in the world. */
	@Nullable
	GlobalPos of(IGridNode node) {
		BlockPos pos = node.getLevel() == null ? null : GridParts.position(node);
		if (pos == null) {
			return null;
		}
		ResourceKey<Level> dimension = node.getLevel().dimension();
		int at = next++;
		if (at < places.size()) {
			GlobalPos last = places.get(at);
			if (last.dimension() == dimension && last.pos().equals(pos)) {
				return last;
			}
		}
		changed = true;
		GlobalPos place = GlobalPos.of(dimension, pos);
		if (at < places.size()) {
			places.set(at, place);
		} else {
			places.add(place);
		}
		return place;
	}

	/** Ends a scan. Returns whether any place is not the same as in the scan before. */
	boolean finish() {
		if (next < places.size()) {
			places.subList(next, places.size()).clear();
			changed = true;
		}
		boolean moved = changed;
		changed = false;
		return moved;
	}

	Set<GlobalPos> all() {
		return new HashSet<>(places);
	}
}
