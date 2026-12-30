package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.neoforge.gametest.PlayersSite.Device;
import com.fiw.synapse.p2p.P2PManagerMenu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

import appeng.api.networking.security.IActionHost;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;

/** Who may use which screen on a {@link PlayersSite}, worked out without the mod's own checks. */
final class PlayersRights {
	/** The last screen of a player: its packets may still be on the way when it is gone. */
	record Shown(AbstractContainerMenu menu, Device device, Object owner) {
	}

	private final PlayersSite site;

	PlayersRights(PlayersSite site) {
		this.site = site;
	}

	/** What the guard promises, worked out here on its own. */
	boolean entitled(ServerPlayer player, Shown last) {
		if (last == null || player.containerMenu != last.menu || player.isSpectator()) {
			return false;
		}
		// The cards of a player work from anywhere.
		if (last.device != null && (isAway(player) || site.at(last.device) != last.owner)) {
			return false;
		}
		if (last.device == Device.STATION) {
			return site.station().trust().isOwner(player.getUUID());
		}
		if (last.menu instanceof CommunityTerminalMenu || last.menu instanceof CommunityLogMenu
				|| last.device == Device.COMMUNITY
						&& (last.menu instanceof CraftAmountMenu || last.menu instanceof CraftConfirmMenu)) {
			return !isGuarded(last.owner) || !site.station().isLockdown() || isMember(player);
		}
		if (last.device == null && !(last.menu instanceof P2PManagerMenu)) {
			return true;
		}
		return !isGuarded(last.device == null ? site.at(Device.TUNNEL) : last.owner) || isMember(player);
	}

	/** A device that was just placed is on no network yet, and a station that was just placed guards none. */
	private boolean isGuarded(Object device) {
		var node = ((IActionHost) device).getActionableNode();
		var station = site.station().getActionableNode();
		return node != null && station != null && node.getGrid() == station.getGrid();
	}

	private boolean isMember(ServerPlayer player) {
		var trust = site.station().trust();
		return site.station().isLockdown() ? trust.isOwner(player.getUUID()) : trust.isTrusted(player.getUUID());
	}

	boolean isAway(ServerPlayer player) {
		return player.position().distanceTo(site.beside()) > PlayersSite.AWAY / 2;
	}
}
