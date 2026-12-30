package com.fiw.synapse.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.encrypted.CellSlots;

import net.minecraft.world.item.ItemStack;

import appeng.api.storage.cells.StorageCell;
import appeng.blockentity.storage.ChestBlockEntity;

@Mixin(value = ChestBlockEntity.class, remap = false)
public abstract class ChestCellMixin implements CellSlots {
	@Unique
	@Nullable
	private StorageCell synapse$cell;

	@Shadow
	public abstract ItemStack getCell();

	@Inject(method = "wrap", at = @At("HEAD"))
	private void synapse$keep(StorageCell cell, CallbackInfoReturnable<?> callback) {
		synapse$cell = cell;
	}

	@Override
	@Nullable
	public StorageCell synapse$cell(int slot) {
		return getCell().isEmpty() ? null : synapse$cell;
	}
}
