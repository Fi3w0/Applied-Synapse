package com.fiw.synapse.encrypted;

import org.jetbrains.annotations.Nullable;

import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.storage.cells.StorageCell;

/** The opened cells of AE2's drive and chest, which this AE2 version keeps to itself. */
public interface CellSlots {
	@Nullable
	StorageCell synapse$cell(int slot);

	/** The cell in a slot as its own mod opened it, or null. */
	@Nullable
	static StorageCell cell(IChestOrDrive holder, int slot) {
		// Asking for its state makes AE2 open a cell that was just put in.
		holder.getCellStatus(slot);
		return holder instanceof CellSlots cells ? cells.synapse$cell(slot) : null;
	}
}
