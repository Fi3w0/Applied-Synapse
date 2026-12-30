package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.security.LoggedStorage;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.level.ServerPlayer;

import appeng.api.networking.storage.IStorageService;
import appeng.api.storage.MEStorage;
import appeng.core.sync.packets.FillCraftingGridFromRecipePacket;
import appeng.menu.me.common.MEStorageMenu;

/** A recipe picked in JEI and the like fills the crafting grid straight from the network, past the menu's storage. */
@Mixin(FillCraftingGridFromRecipePacket.class)
abstract class FillCraftingGridMixin {
	@WrapOperation(remap = false, method = "serverPacketData",
			at = @At(value = "INVOKE", target = "Lappeng/api/networking/storage/IStorageService;getInventory()Lappeng/api/storage/MEStorage;"))
	private MEStorage applied_synapse$logged(IStorageService service, Operation<MEStorage> original,
			@Local(argsOnly = true) ServerPlayer player) {
		MEStorage storage = original.call(service);
		return player.containerMenu instanceof MEStorageMenu menu ? LoggedStorage.of(storage, menu.getHost()) : storage;
	}
}
