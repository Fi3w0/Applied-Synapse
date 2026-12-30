package com.fiw.synapse.grid;

import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.me.InWorldGridNode;
import appeng.parts.AEBasePart;

/**
 * Finds devices by kind through AE2's own index, without a walk over every cable of the network. AE2 sorts
 * them by their exact class, so asking it for a base class or an interface finds nothing; this does. What looks every
 * tick has a loop of its own, which can stop at the first match and allocates nothing.
 */
public final class GridParts {
	private GridParts() {
	}

	/** Hands over the nodes whose owner is of a class that {@code kind} accepts. */
	public static void each(IGrid grid, Predicate<Class<?>> kind, Consumer<IGridNode> action) {
		for (Class<?> type : grid.getMachineClasses()) {
			if (kind.test(type)) {
				grid.getMachineNodes(type).forEach(action);
			}
		}
	}

	/** The block a device sits in, or null for a node with no place in the world. */
	@Nullable
	public static BlockPos position(IGridNode node) {
		Object owner = node.getOwner();
		if (owner instanceof BlockEntity block) {
			return block.getBlockPos();
		}
		if (owner instanceof AEBasePart part && part.getBlockEntity() != null) {
			return part.getBlockEntity().getBlockPos();
		}
		return node instanceof InWorldGridNode inWorld ? inWorld.getLocation() : null;
	}
}
