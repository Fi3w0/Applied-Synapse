package com.fiw.synapse.mixin;

import appeng.api.storage.ITerminalHost;
import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.QueueFallback;
import com.fiw.synapse.crafting.queue.QueueableMenu;
import com.fiw.synapse.security.MenuGuard;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.helpers.IMenuCraftingPacket;
import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.me.crafting.CraftConfirmMenu;

/**
 * Crafting Queue: AE2 has no way to add a fallback to its confirm screen, so when no CPU can
 * take the job, Start puts it in a queue instead. All of it is checked here on the server.
 */
@Mixin(CraftConfirmMenu.class)
abstract class CraftConfirmMenuMixin extends AEBaseMenu implements QueueableMenu {
	@Shadow
	private ICraftingPlan result;

	@Shadow
	private List<IMenuCraftingPacket.AutoCraftEntry> autoCraftingQueue;

	@Shadow
	@Final
	private ITerminalHost host;

	@Shadow
	private IGrid getGrid() {
		throw new AssertionError();
	}

	@Unique
	@GuiSync(90)
	public boolean applied_synapse$queued;

	private CraftConfirmMenuMixin(MenuType<?> type, int id, Inventory inventory, Object host) {
		super(type, id, inventory, host);
	}

	@Override
	public boolean applied_synapse$queueable() {
		return applied_synapse$queued;
	}

	@Unique
	private boolean applied_synapse$mayCraft() {
		return stillValid(getPlayer()) && MenuGuard.mayAct(getPlayer(), this)
				&& !(host instanceof CommunityTerminalPart community && result != null
						&& !community.isPublic(result.finalOutput().what()));
	}

	@Inject(method = "broadcastChanges", at = @At("HEAD"))
	private void applied_synapse$offer(CallbackInfo info) {
		if (isServerSide()) {
			IGrid grid = getGrid();
			applied_synapse$queued = applied_synapse$mayCraft() && grid != null
					&& QueueFallback.queueFor(grid, getPlayer(), result) != null;
		}
	}

	@Inject(remap = false, method = "startJob", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$enqueue(CallbackInfo info) {
		if (isClientSide()) {
			return;
		}
		if (!applied_synapse$mayCraft()) {
			info.cancel();
			return;
		}
		IGrid grid = getGrid();
		CraftingQueueBlockEntity queue = grid == null ? null : QueueFallback.queueFor(grid, getPlayer(), result);
		if (queue == null || !queue.enqueue(result.finalOutput().what(), result.finalOutput().amount(),
				getPlayer())) {
			return;
		}
		info.cancel();
		CraftConfirmMenu self = (CraftConfirmMenu) (Object) this;
		self.setAutoStart(false);
		if (getPlayer() instanceof ServerPlayer player) {
			player.displayClientMessage(Component.translatable("message.applied_synapse.crafting_queue.added",
					result.finalOutput().what().getDisplayName()), true);
			if (autoCraftingQueue != null && !autoCraftingQueue.isEmpty()) {
				CraftConfirmMenu.openWithCraftingList(getActionHost(), player, getLocator(), autoCraftingQueue);
				return;
			}
		}
		host.returnToMainMenu(getPlayer(), self);
	}
}
