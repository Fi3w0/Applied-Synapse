package com.fiw.synapse.gametest;

import net.minecraft.util.SignatureValidator;
import com.mojang.authlib.GameProfile;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.level.storage.LevelResource;

/** GameTestServer supplies no profile cache. Give offline owner lookups a real cache inside the test world. */
final class TestProfiles {
	static void add(MinecraftServer server, GameProfile profile) {
		ready(server);
		server.getProfileCache().add(profile);
	}

	/** The game asks the cache itself when a player joins. */
	static void ready(MinecraftServer server) {
		if (server.getProfileCache() == null) {
			var file = server.getWorldPath(LevelResource.ROOT).resolve("test-profiles.json");
			var cache = new GameProfileCache(server.getProfileRepository(), file.toFile());
			try {
				var field = MinecraftServer.class.getDeclaredField("services");
				field.setAccessible(true);
				field.set(server, new Services(server.getSessionService(), SignatureValidator.NO_VALIDATION,
						server.getProfileRepository(), cache));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	private TestProfiles() {
	}
}
