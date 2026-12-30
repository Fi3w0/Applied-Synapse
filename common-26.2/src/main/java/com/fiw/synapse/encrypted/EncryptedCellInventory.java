package com.fiw.synapse.encrypted;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

import appeng.api.config.Actionable;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.CellState;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;

/**
 * An Encrypted Storage Cell in a drive or chest: the sealed AE2 cell, readable only while the
 * drive sits on a network guarded by the cell's owner. Locked, it lists nothing, takes nothing
 * and gives nothing, and its light shows red. The sealed cell's data is never touched while
 * locked, so nothing is lost or copied either way.
 * <p>
 * The drive is learned from {@link CellBinder}, which visits drives on guarded networks; AE2
 * only hands a cell its drive's save callback.
 */
public final class EncryptedCellInventory implements StorageCell {
	private final ItemStack outer;
	private final ItemStack inner;
	private final StorageCell sealed;
	@Nullable
	private final ISaveProvider host;
	@Nullable
	private IGridNode drive;
	private boolean dirty;

	private EncryptedCellInventory(ItemStack outer, ItemStack inner, @Nullable ISaveProvider host) {
		this.outer = outer;
		this.inner = inner;
		this.host = host;
		this.sealed = StorageCells.getCellInventory(inner, this::sealedChanged);
	}

	@Nullable
	static EncryptedCellInventory open(ItemStack outer, @Nullable ISaveProvider host) {
		var template = outer.get(EncryptedContent.sealedCell.get());
		if (template == null) {
			return null;
		}
		ItemStack inner = template.create();
		if (inner.isEmpty() || inner.getItem() instanceof EncryptedCellItem || !StorageCells.isCellHandled(inner)) {
			return null;
		}
		EncryptedCellInventory inv = new EncryptedCellInventory(outer, inner, host);
		if (inv.sealed == null) {
			return null;
		}
		CellBinder.cellOpened(host);
		return inv;
	}

	/**
	 * Tells the cell which drive holds it. A cell nobody owns yet becomes the station owner's.
	 *
	 * @return true when the cell's owner or unlocked state changed
	 */
	boolean bind(IGridNode driveNode, SecurityStationBlockEntity station) {
		boolean wasUnlocked = isUnlocked();
		drive = driveNode;
		boolean bound = false;
		if (!outer.has(EncryptedContent.owner.get())) {
			outer.set(EncryptedContent.owner.get(), new CellOwner(station.trust().owner(), station.trust().ownerName()));
			if (host != null) {
				host.saveChanges();
			}
			bound = true;
		}
		return bound || wasUnlocked != isUnlocked();
	}

	/** Open only on a network whose guarding station belongs to the cell's owner. */
	public boolean isUnlocked() {
		CellOwner owner = outer.get(EncryptedContent.owner.get());
		if (owner == null || drive == null) {
			return false;
		}
		NetworkGuard guard = GuardRules.guardOf(drive);
		SecurityStationBlockEntity station = guard == null ? null : guard.station();
		return station != null && station.trust().isOwner(owner.id());
	}

	private void sealedChanged() {
		dirty = true;
		if (host != null) {
			host.saveChanges();
		} else {
			persist();
		}
	}

	@Override
	public void persist() {
		sealed.persist();
		if (dirty) {
			dirty = false;
			outer.set(EncryptedContent.sealedCell.get(), ItemStackTemplate.fromNonEmptyStack(inner));
		}
	}

	@Override
	public CellState getStatus() {
		return isUnlocked() ? sealed.getStatus() : CellState.FULL;
	}

	@Override
	public double getIdleDrain() {
		return sealed.getIdleDrain() + EncryptedContent.EXTRA_DRAIN;
	}

	@Override
	public boolean canFitInsideCell() {
		return sealed.canFitInsideCell();
	}

	@Override
	public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
		return isUnlocked() && sealed.isPreferredStorageFor(what, source);
	}

	@Override
	public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
		return isUnlocked() ? sealed.insert(what, amount, mode, source) : 0;
	}

	@Override
	public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
		return isUnlocked() ? sealed.extract(what, amount, mode, source) : 0;
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		if (isUnlocked()) {
			sealed.getAvailableStacks(out);
		}
	}

	@Override
	public Component getDescription() {
		return outer.getHoverName();
	}
}
