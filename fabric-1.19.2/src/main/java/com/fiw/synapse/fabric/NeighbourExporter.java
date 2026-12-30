package com.fiw.synapse.fabric;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import com.fiw.synapse.stock.ItemExporter;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.util.Platform;

/** Exports excess items or fluids into inventories and tanks on the six faces. */
final class NeighbourExporter implements ItemExporter {
	@Override
	public long export(ServerLevel level, BlockPos from, AEKey key, long amount, Actionable mode) {
		long left = amount;
		var seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Direction side : Direction.values()) {
			BlockPos pos = from.relative(side);
			if (left <= 0 || !Platform.areBlockEntitiesTicking(level, pos) || GridHelper.getNodeHost(level, pos) != null
					|| level.getBlockEntity(pos) == null) {
				continue;
			}
			if (key instanceof AEItemKey item) {
				left -= insert(ItemStorage.SIDED.find(level, pos, side.getOpposite()), item.toVariant(), left, mode, seen);
			} else if (key instanceof AEFluidKey fluid) {
				left -= insert(FluidStorage.SIDED.find(level, pos, side.getOpposite()), fluid.toVariant(), left, mode, seen);
			}
		}
		return amount - left;
	}

	private static <V> long insert(Storage<V> into, V what, long amount, Actionable mode, Set<Object> seen) {
		if (into == null || !into.supportsInsertion() || !seen.add(into)) {
			return 0;
		}
		try (Transaction transaction = Transaction.openOuter()) {
			long moved = com.fiw.synapse.Numbers.clamp(into.insert(what, amount, transaction), 0, amount);
			if (mode == Actionable.MODULATE) {
				transaction.commit();
			}
			return moved;
		}
	}
}
