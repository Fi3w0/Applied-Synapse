package com.fiw.synapse.machine;

import com.fiw.synapse.codec.SynapsePayload;

import net.minecraft.world.entity.player.Player;

/** A packet that needs nothing but its player: the sender on the server, the local player on the client. */
public interface PlayerPayload extends SynapsePayload {
	void apply(Player player);
}
