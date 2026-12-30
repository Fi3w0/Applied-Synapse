package com.fiw.synapse.grid;

import java.util.Optional;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import com.mojang.authlib.GameProfile;

/** The name behind a player id: from the player when online, else from what the server remembers. */
public final class PlayerNames {
	private static final int SHORT_ID = 8;

	public static Optional<String> find(MinecraftServer server, UUID id) {
		var online = server.getPlayerList().getPlayer(id);
		return online != null ? Optional.of(online.getGameProfile().getName())
				: Optional.ofNullable(server.getProfileCache()).flatMap(cache -> cache.get(id)).map(GameProfile::getName);
	}

	/** The name, or the start of the id for a player this server has never seen. */
	public static String orShortId(MinecraftServer server, UUID id) {
		return find(server, id).orElseGet(() -> id.toString().substring(0, SHORT_ID));
	}

	private PlayerNames() {
	}
}
