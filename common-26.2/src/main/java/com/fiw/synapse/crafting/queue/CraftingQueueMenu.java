package com.fiw.synapse.crafting.queue;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.machine.CheckedMenu;
import com.fiw.synapse.machine.MenuSnapshot;
import com.fiw.synapse.security.GuardedMenu;
import com.fiw.synapse.security.MenuGuard;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEKey;

/** Container menu for the ME Crafting Queue block. */
public final class CraftingQueueMenu extends CheckedMenu implements GuardedMenu {
	private static final int SYNC_INTERVAL = 10;

	@Nullable
	private final CraftingQueueBlockEntity host;
	private final MenuSnapshot<CraftingQueueSyncPayload> snapshot;

	/** Client constructor. */
	public CraftingQueueMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, null);
	}

	/** Server constructor. */
	public CraftingQueueMenu(int containerId, Inventory inventory, @Nullable CraftingQueueBlockEntity host) {
		super(CraftingQueueContent.menu.get(), containerId, inventory, host);
		this.host = host;
		this.snapshot = new MenuSnapshot<>(inventory.player, SYNC_INTERVAL, CraftingQueueSyncPayload.empty(containerId),
				this::look);
	}

	public MenuSnapshot<CraftingQueueSyncPayload> snapshot() {
		return snapshot;
	}

	private CraftingQueueSyncPayload look() {
		CpuLoad cpus = host.cpus();
		return new CraftingQueueSyncPayload(containerId, host.node().isActive(), cpus.busy(), cpus.total(),
				host.lastStatus(), host.lastError(), host.craftables(), host.queue());
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (host != null) {
			snapshot.tick();
		}
	}

	public boolean enqueue(AEKey key, long amount) {
		if (host == null) {
			return false;
		}
		boolean ok = host.enqueue(key, amount, getPlayer());
		snapshot.refresh();
		return ok;
	}

	public boolean cancel(long jobId) {
		if (host == null) {
			return false;
		}
		boolean ok = host.cancel(jobId);
		snapshot.refresh();
		return ok;
	}

	public boolean move(long jobId, int delta) {
		if (host == null) {
			return false;
		}
		boolean ok = host.move(jobId, delta);
		snapshot.refresh();
		return ok;
	}

	public void clearQueue() {
		if (host != null) {
			host.clearQueue();
			snapshot.refresh();
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotId) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return host == null
				|| super.stillValid(player) && host.isUsableBy(player) && MenuGuard.mayOpen(player, this);
	}

	@Override
	@Nullable
	public IGridNode guardNode() {
		return host == null ? null : host.getActionableNode();
	}
}
