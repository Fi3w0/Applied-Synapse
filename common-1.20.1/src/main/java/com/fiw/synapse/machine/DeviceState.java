package com.fiw.synapse.machine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;

import appeng.api.networking.IManagedGridNode;

/** Why a device is not on its network, for the screens: without it a player can only guess. */
public final class DeviceState {
	private DeviceState() {
	}

	/** Null while the device has power and its channel. */
	@Nullable
	public static Component offline(IManagedGridNode node) {
		if (node.isActive()) {
			return null;
		}
		boolean channel = node.isPowered() && node.getNode() != null && !node.getNode().meetsChannelRequirements();
		return Component.translatable(channel ? "tooltip.applied_synapse.stock_keeper.no_channel"
				: "tooltip.applied_synapse.stock_keeper.offline");
	}
}
