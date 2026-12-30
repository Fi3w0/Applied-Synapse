package com.fiw.synapse.encrypted;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;

import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.ICellHandler;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;

/** Gives AE2 the locked view of an Encrypted Storage Cell. Registered with {@code StorageCells}. */
public final class EncryptedCellHandler implements ICellHandler {
	public static final EncryptedCellHandler INSTANCE = new EncryptedCellHandler();

	private EncryptedCellHandler() {
	}

	@Override
	public boolean isCell(ItemStack stack) {
		if (!(stack.getItem() instanceof EncryptedCellItem)) {
			return false;
		}
		var template = stack.get(EncryptedContent.sealedCell.get());
		if (template == null) {
			return false;
		}
		ItemStack inner = template.create();
		return !inner.isEmpty() && !(inner.getItem() instanceof EncryptedCellItem) && StorageCells.isCellHandled(inner);
	}

	@Override
	@Nullable
	public StorageCell getCellInventory(ItemStack stack, @Nullable ISaveProvider host) {
		return isCell(stack) ? EncryptedCellInventory.open(stack, host) : null;
	}
}
