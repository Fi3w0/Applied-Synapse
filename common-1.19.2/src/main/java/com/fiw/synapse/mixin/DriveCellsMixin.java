package com.fiw.synapse.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.fiw.synapse.encrypted.CellSlots;

import appeng.api.storage.cells.StorageCell;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.me.storage.DriveWatcher;

@Mixin(value = DriveBlockEntity.class, remap = false)
public abstract class DriveCellsMixin implements CellSlots {
	@Shadow
	@Final
	private DriveWatcher[] invBySlot;

	@Override
	@Nullable
	public StorageCell synapse$cell(int slot) {
		return invBySlot[slot] != null
				&& ((DelegatingInventoryAccessor) invBySlot[slot]).synapse$delegate() instanceof StorageCell cell ? cell : null;
	}
}
