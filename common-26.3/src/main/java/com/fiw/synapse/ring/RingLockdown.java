package com.fiw.synapse.ring;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.milestone.Milestone;
import com.fiw.synapse.security.MenuGuard;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

/**
 * Remote lockdown from a worn ME Ring: lets the owner of a guarded network lock or unlock every
 * terminal on that network without walking back to the Security Station.
 */
public final class RingLockdown {
	private RingLockdown() {
	}

	/** Toggles lockdown on the linked network's Security Station, if the wearer owns it. */
	public static void toggle(Player player) {
		if (!FeatureToggleManager.isEnabled(FeatureId.RING_LOCKDOWN)) {
			player.sendOverlayMessage(FeatureToggleManager.disabledMessage(FeatureId.RING_LOCKDOWN.id()));
			return;
		}
		RingNetwork network = RingNetwork.connect(player);
		if (network == null) {
			player.sendOverlayMessage(RingNetwork.whyNot(player));
			return;
		}
		NetworkGuard guard = NetworkGuard.of(network.grid());
		SecurityStationBlockEntity station = guard == null ? null : guard.station();
		if (station == null) {
			player.sendOverlayMessage(Component.translatable("ring.applied_synapse.lockdown.no_station"));
			return;
		}
		if (!station.isOwner(player)) {
			player.sendOverlayMessage(Component.translatable("ring.applied_synapse.lockdown.not_owner"));
			return;
		}
		double cost = RingContent.settings.get().energyPerItem();
		if (!MeRingItem.use(network.ring().stack(), cost)) {
			player.sendOverlayMessage(Component.translatable("ring.applied_synapse.status.no_power"));
			return;
		}
		boolean locked = !station.isLockdown();
		station.setLockdown(locked);
		network.fired();
		if (locked && player.level() instanceof ServerLevel serverLevel) {
			MenuGuard.evictOpenScreens(serverLevel.getServer(), guard);
			Milestone.LOCKDOWN.reach(player);
		}
		player.sendOverlayMessage(Component.translatable(
				locked ? "ring.applied_synapse.lockdown.on" : "ring.applied_synapse.lockdown.off"));
	}

	/** True when the player wears an online ring linked to a network whose Security Station they own. */
	static boolean canLockdown(Player player, @Nullable RingNetwork network) {
		if (network == null || !FeatureToggleManager.isEnabled(FeatureId.RING_LOCKDOWN)) {
			return false;
		}
		NetworkGuard guard = NetworkGuard.of(network.grid());
		return guard != null && guard.isOwner(player.getUUID());
	}

	static boolean isLockdown(@Nullable RingNetwork network) {
		if (network == null) {
			return false;
		}
		NetworkGuard guard = NetworkGuard.of(network.grid());
		return guard != null && guard.isLockdown();
	}
}
