package com.fiw.synapse.neoforge.clienttest;

import java.io.IOException;

import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** A fresh superflat survival world per scenario, deleted before it is made again. */
final class TestWorld {
	private static final String ID = "synapse-clienttest";

	static void create(TestClient test) {
		test.client(() -> {
			delete(test);
			LevelSettings settings = new LevelSettings(ID, GameType.SURVIVAL,
					new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true,
					WorldDataConfiguration.DEFAULT);
			test.minecraft.createWorldOpenFlows().createFreshLevel(ID, settings,
					new WorldOptions(1L, false, false), registries -> registries
							.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
							.getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), new TitleScreen());
		});
		test.waitClient("the world", () -> test.minecraft.player != null && test.minecraft.level != null
				&& test.minecraft.gui.screen() == null && test.minecraft.gui.overlay() == null);
		test.waitTicks(40);
	}

	static void leave(TestClient test) {
		test.client(() -> {
			if (test.minecraft.level != null) {
				test.minecraft.disconnectFromWorld(Component.literal("client test done"));
			}
		});
		test.waitClient("the world to close", () -> test.minecraft.level == null
				&& test.minecraft.getSingleplayerServer() == null);
	}

	private static void delete(TestClient test) {
		var saves = test.minecraft.getLevelSource();
		if (!saves.levelExists(ID)) {
			return;
		}
		try (var access = saves.createAccess(ID)) {
			access.deleteLevel();
		} catch (IOException e) {
			throw new IllegalStateException("could not delete the old test world", e);
		}
	}

	private TestWorld() {
	}
}
