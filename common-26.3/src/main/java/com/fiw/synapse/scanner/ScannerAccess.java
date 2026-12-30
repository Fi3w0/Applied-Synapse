package com.fiw.synapse.scanner;

import java.util.UUID;

import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.security.NetworkGuard;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;

/**
 * Who may see a network's problems: an operator may see any network (to help a player), other
 * players only a network on which they placed at least one device, unless the server turns
 * {@code owner_only} off.
 */
public final class ScannerAccess {
	private ScannerAccess() {
	}

	public static boolean canView(ServerPlayer player, IGrid grid, ScannerSettings settings) {
		if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
			return true;
		}
		NetworkGuard guard = NetworkGuard.of(grid);
		if (guard != null && guard.isGuarded()) {
			return guard.mayUse(player.getUUID());
		}
		if (!settings.ownerOnly()) {
			return true;
		}
		UUID id = player.getUUID();
		for (IGridNode node : grid.getNodes()) {
			if (id.equals(node.getOwningPlayerProfileId())) {
				return true;
			}
		}
		return false;
	}
}
