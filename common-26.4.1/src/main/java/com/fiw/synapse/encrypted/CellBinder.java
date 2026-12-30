package com.fiw.synapse.encrypted;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.NetworkGuardService;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.cells.ISaveProvider;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.grid.AENetworkedBlockEntity;

/** Tells every Encrypted Storage Cell in the drives and chests of a guarded network where it is. */
public final class CellBinder {
	private static volatile long openGeneration;
	private static long displayUpdates;

	private CellBinder() {
	}

	/** Number of Drive/ME Chest display+storage refreshes triggered by cell lock/unlock changes. */
	public static long displayUpdates() {
		return displayUpdates;
	}

	/**
	 * Notifies the owning network (or all networks if the host has no grid node) that an encrypted
	 * cell inventory was opened and needs binding on the next server end-tick.
	 */
	public static void cellOpened(@Nullable ISaveProvider host) {
		if (host == null) {
			// Only looked into, by a tooltip, an IO Port or a workbench: no drive holds it.
			return;
		}
		if (host instanceof IActionHost actionHost) {
			// A node that is not on a grid yet has no guard; NetworkGuardService.addNode marks the cells when it joins.
			if (GuardRules.guardOf(actionHost.getActionableNode()) instanceof NetworkGuardService service) {
				service.markCellsDirty();
			}
			return;
		}
		openGeneration++;
	}

	/** Monotonic counter bumped only when an encrypted cell opens in a non-grid host. */
	public static long generation() {
		return openGeneration;
	}

	/** Binds encrypted cells in the given drive/chest nodes without scanning other machine classes. */
	public static int bindDrives(Iterable<IGridNode> drives, SecurityStationBlockEntity station) {
		int scanned = 0;
		for (IGridNode node : drives) {
			if (node.getOwner() instanceof IChestOrDrive drive) {
				scanned++;
				boolean changed = false;
				for (int slot = 0; slot < drive.getCellCount(); slot++) {
					if (drive.getOriginalCellInventory(slot) instanceof EncryptedCellInventory cell
							&& cell.bind(node, station)) {
						changed = true;
					}
				}
				if (changed) {
					refreshDrive(node);
				}
			}
		}
		return scanned;
	}

	/** Refreshes drives holding encrypted cells after a network loses its guarding station. */
	public static void refreshDrives(Iterable<IGridNode> drives) {
		for (IGridNode node : drives) {
			if (node.getOwner() instanceof IChestOrDrive drive && hasEncryptedCell(drive)) {
				refreshDrive(node);
			}
		}
	}

	private static boolean hasEncryptedCell(IChestOrDrive drive) {
		for (int slot = 0; slot < drive.getCellCount(); slot++) {
			if (drive.getOriginalCellInventory(slot) instanceof EncryptedCellInventory) {
				return true;
			}
		}
		return false;
	}

	private static void refreshDrive(IGridNode node) {
		displayUpdates++;
		if (node.getOwner() instanceof AENetworkedBlockEntity netBe) {
			IStorageProvider.requestUpdate(netBe.getMainNode());
			netBe.getMainNode().ifPresent((grid, n) -> grid.getStorageService().invalidateCache());
		}
		if (node.getOwner() instanceof AEBaseBlockEntity be) {
			be.markForUpdate();
		}
	}
}
