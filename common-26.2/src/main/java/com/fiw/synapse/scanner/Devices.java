package com.fiw.synapse.scanner;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;

import appeng.api.networking.IGridNode;
import appeng.parts.AEBasePart;

/** Where a network device is and what to call it in the report. */
final class Devices {
	private Devices() {
	}

	/** One device: its block, and for a part the side it is on, since a cable can carry six of them. */
	record Device(GlobalPos pos, @Nullable Direction side) {
		static Device of(GlobalPos pos, @Nullable Object owner) {
			return new Device(pos, owner instanceof AEBasePart part ? part.getSide() : null);
		}
	}

	static Component name(IGridNode node) {
		var item = node.getVisualRepresentation();
		if (item != null) {
			return item.getDisplayName();
		}
		Object owner = node.getOwner();
		return Component.literal(owner != null ? owner.getClass().getSimpleName() : "?");
	}

	static ProblemBox box(ProblemKind kind, GlobalPos pos) {
		BlockPos p = pos.pos();
		return ProblemBox.block(kind, p.getX(), p.getY(), p.getZ());
	}
}
