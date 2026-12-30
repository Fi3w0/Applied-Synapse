package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.security.LoggedStorage;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import appeng.api.storage.ITerminalHost;
import appeng.api.storage.MEStorage;
import appeng.menu.me.items.CraftingTermMenu;

/**
 * The output slot of a Crafting Terminal fills the grid again from a storage of its own, not from the
 * one {@link MEStorageMenuMixin} logs.
 */
@Mixin(CraftingTermMenu.class)
abstract class CraftingTermMenuMixin {
	@WrapOperation(method = "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Inventory;Lappeng/api/storage/ITerminalHost;Z)V",
			at = @At(value = "INVOKE", target = "Lappeng/api/storage/ITerminalHost;getInventory()Lappeng/api/storage/MEStorage;"))
	private MEStorage applied_synapse$logged(ITerminalHost host, Operation<MEStorage> original) {
		return LoggedStorage.of(original.call(host), host);
	}
}
