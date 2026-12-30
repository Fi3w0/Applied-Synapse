package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Unique;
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

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import appeng.parts.AEBasePart;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.IGridNode;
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

	@Shadow
	@Final
	protected MEStorage storage;

	@Shadow
	private IGridNode networkNode;

	private MEStorageMenuMixin(MenuType<?> type, int id, Inventory inventory, Object host) {
		super(type, id, inventory, host);
	}

	@WrapOperation(method = "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Inventory;Lappeng/api/storage/ITerminalHost;Z)V",
			at = @At(value = "INVOKE", target = "Lappeng/api/storage/ITerminalHost;getInventory()Lappeng/api/storage/MEStorage;"))
	private MEStorage applied_synapse$logged(ITerminalHost host, Operation<MEStorage> original) {
		return LoggedStorage.of(original.call(host), host);
	}

	/** AE2 closes the screen when its host has another storage than at the start. Ours still is the same one. */
	@WrapOperation(method = "broadcastChanges",
			at = @At(value = "INVOKE", target = "Lappeng/api/storage/ITerminalHost;getInventory()Lappeng/api/storage/MEStorage;"))
	private MEStorage applied_synapse$sameStorage(ITerminalHost host, Operation<MEStorage> original) {
		MEStorage now = original.call(host);
		return LoggedStorage.logs(storage, now) ? storage : now;
	}

	/**
	 * Closes the screen instead of updating it when its terminal is gone or out of bounds. AE2 15 would ask the
	 * network node of a terminal that was broken in this very tick, which throws.
	 */
	@Inject(method = "broadcastChanges", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$checkValid(CallbackInfo info) {
		if (isServerSide() && (applied_synapse$isGone()
				|| host instanceof HoloTerminalBlockEntity && !MenuGuard.mayAct(getPlayer(), this))) {
			setValidMenu(false);
			info.cancel();
		}
	}

	@Unique
	private boolean applied_synapse$isGone() {
		return networkNode != null && (host instanceof BlockEntity || host instanceof AEBasePart)
				&& host instanceof IActionHost machine && machine.getActionableNode() == null;
	}

	@Inject(remap = false, method = "handleNetworkInteraction", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$guardInteraction(ServerPlayer player, @Nullable AEKey clickedKey,
			InventoryAction action, CallbackInfo info) {
		if (!MenuGuard.mayAct(player, this)) {
			info.cancel();
		}
	}

	@Inject(remap = false, method = "transferStackToMenu", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$guardTransfer(ItemStack input, CallbackInfoReturnable<ItemStack> cir) {
		if (isServerSide() && (!stillValid(getPlayer()) || !MenuGuard.mayAct(getPlayer(), this))) {
			cir.setReturnValue(input);
		}
	}
}
