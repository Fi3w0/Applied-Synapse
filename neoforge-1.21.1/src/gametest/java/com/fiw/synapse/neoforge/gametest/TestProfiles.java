package com.fiw.synapse.neoforge.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ServicesKeySet;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.level.storage.LevelResource;

/** GameTestServer supplies no profile cache. Give offline owner lookups a real cache inside the test world. */
final class TestProfiles {
	static void add(MinecraftServer server, GameProfile profile) {
		if (server.getProfileCache() == null) {
			var file = server.getWorldPath(LevelResource.ROOT).resolve("test-profiles.json");
			var cache = new GameProfileCache(server.getProfileRepository(), file.toFile());
			try {
				var field = MinecraftServer.class.getDeclaredField("services");
				field.setAccessible(true);
				field.set(server, new Services(server.getSessionService(), ServicesKeySet.EMPTY,
						server.getProfileRepository(), cache));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
		server.getProfileCache().add(profile);
	}

	private TestProfiles() {
	}
}
