package com.fiw.synapse.codec;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;

/**
 * Loader-neutral packet sender hooks wired by the Forge (or Fabric) entry point.
 */
public final class NetBridge {
	private static BiConsumer<ServerPlayer, SynapsePayload> toPlayer = (p, m) -> {
		throw new IllegalStateException("NetBridge.toPlayer not initialized");
	};
	private static Consumer<SynapsePayload> toServer = m -> {
		throw new IllegalStateException("NetBridge.toServer not initialized");
	};

	private NetBridge() {
	}

	public static void setToPlayer(BiConsumer<ServerPlayer, SynapsePayload> sender) {
		toPlayer = sender;
	}

	public static void setToServer(Consumer<SynapsePayload> sender) {
		toServer = sender;
	}

	public static void sendToPlayer(ServerPlayer player, SynapsePayload payload) {
		toPlayer.accept(player, payload);
	}

	public static void sendToServer(SynapsePayload payload) {
		toServer.accept(payload);
	}
}
