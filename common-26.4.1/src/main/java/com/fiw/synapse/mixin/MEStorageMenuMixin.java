package com.fiw.synapse.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.security.LoggedStorage;
import com.fiw.synapse.security.MenuGuard;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEKey;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.MEStorage;
import appeng.helpers.InventoryAction;
import appeng.menu.AEBaseMenu;
import appeng.menu.me.common.MEStorageMenu;

/**
 * Access log and server-side terminal menu guards: wraps host storage in
 * {@link LoggedStorage}, enforces Holo Terminal reach/spectator/toggle validity, and blocks
 * same-tick AE2 terminal packets once a viewer loses access.
 */
@Mixin(MEStorageMenu.class)
abstract class MEStorageMenuMixin extends AEBaseMenu {
	@Shadow
	@Final
	private ITerminalHost host;

	private MEStorageMenuMixin(MenuType<?> type, int id, Inventory inventory, Object host) {
		super(type, id, inventory, host);
	}

	@WrapOperation(method = "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Inventory;Lappeng/api/storage/ITerminalHost;Z)V",
			at = @At(value = "INVOKE", target = "Lappeng/api/storage/ITerminalHost;getInventory()Lappeng/api/storage/MEStorage;"))
	private MEStorage applied_synapse$logged(ITerminalHost host, Operation<MEStorage> original) {
		return LoggedStorage.of(original.call(host), host);
	}

	@Inject(method = "broadcastChanges", at = @At("HEAD"))
	private void applied_synapse$checkHoloValid(CallbackInfo info) {
		if (isServerSide() && host instanceof HoloTerminalBlockEntity && !MenuGuard.mayAct(getPlayer(), this)) {
			setValidMenu(false);
		}
	}

	@Inject(method = "handleNetworkInteraction", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$guardInteraction(ServerPlayer player, @Nullable AEKey clickedKey,
			InventoryAction action, CallbackInfo info) {
		if (!MenuGuard.mayAct(player, this)) {
			info.cancel();
		}
	}

	@Inject(method = "transferStackToMenu", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$guardTransfer(ItemStack input, CallbackInfoReturnable<Integer> cir) {
		if (isServerSide() && (!stillValid(getPlayer()) || !MenuGuard.mayAct(getPlayer(), this))) {
			cir.setReturnValue(0);
		}
	}
}
