package com.fiw.synapse.machine;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

/** A packet that needs nothing but its player: the sender on the server, the local player on the client. */
public interface PlayerPayload extends CustomPacketPayload {
	void apply(Player player);
}
