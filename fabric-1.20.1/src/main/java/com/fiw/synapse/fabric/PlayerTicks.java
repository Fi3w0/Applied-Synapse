package com.fiw.synapse.fabric;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;

/** Work done once a tick for every player on the server, at the end of the player's own tick. */
public final class PlayerTicks {
	private static final List<Consumer<ServerPlayer>> WORK = new ArrayList<>();

	public static void each(Consumer<ServerPlayer> work) {
		WORK.add(work);
	}

	public static void run(ServerPlayer player) {
		WORK.forEach(work -> work.accept(player));
	}

	private PlayerTicks() {
	}
}
