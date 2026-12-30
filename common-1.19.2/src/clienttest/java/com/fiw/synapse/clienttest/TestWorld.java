package com.fiw.synapse.clienttest;

import java.io.IOException;
import java.nio.file.WatchService;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.electronwill.nightconfig.core.file.FileWatcher;

import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** A fresh superflat survival world per scenario, deleted before it is made again. */
final class TestWorld {
	private static final String ID = "synapse-clienttest";

	static void create(TestClient test) {
		test.client(() -> {
			delete(test);
			LevelSettings settings = new LevelSettings(ID, GameType.SURVIVAL,
					false, Difficulty.PEACEFUL, true, new net.minecraft.world.level.GameRules(),
					DataPackConfig.DEFAULT);
			RegistryAccess registries = RegistryAccess.builtinCopy().freeze();
			test.minecraft.createWorldOpenFlows().createFreshLevel(ID, settings, registries,
					registries.registryOrThrow(Registry.WORLD_PRESET_REGISTRY).getOrThrow(WorldPresets.FLAT)
							.createWorldGenSettings(1L, false, false));
		});
		test.waitClient("the world", () -> test.minecraft.player != null && test.minecraft.level != null
				&& test.minecraft.screen == null && test.minecraft.getOverlay() == null);
		test.waitTicks(40);
	}

	static void leave(TestClient test) {
		var watched = watchedFolders();
		test.client(() -> {
			if (test.minecraft.level != null) {
				test.minecraft.level.disconnect();
				test.minecraft.clearLevel(new TitleScreen());
			}
		});
		test.waitClient("the world to close", () -> test.minecraft.level == null
				&& test.minecraft.getSingleplayerServer() == null);
		watched.removeAll(watchedFolders());
		watched.forEach(TestWorld::close);
	}

	/**
	 * Forge watches the config folder of each world. When the world closes the watcher forgets that folder but
	 * keeps its handle, and a user has 128 of those: too few for as many worlds as a test run opens.
	 */
	private static Set<Object> watchedFolders() {
		return new HashSet<>(((Map<?, ?>) read(FileWatcher.class, FileWatcher.defaultInstance(), "watchedDirs")).values());
	}

	private static void close(Object folder) {
		try {
			((WatchService) read(folder.getClass(), folder, "watchService")).close();
		} catch (IOException e) {
			throw new IllegalStateException("could not stop watching a closed world", e);
		}
	}

	private static Object read(Class<?> type, Object from, String name) {
		try {
			var field = type.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(from);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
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
