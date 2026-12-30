package com.fiw.synapse.forge;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Client-only player lookup isolated behind DistExecutor so dedicated server never loads Minecraft. */
public final class ClientPacketAccess {
	@Nullable
	public static Player localPlayer() {
		return Minecraft.getInstance().player;
	}

	private ClientPacketAccess() {
	}
}
