package com.fiw.synapse.gametest;

import net.minecraftforge.fml.config.ConfigTracker;
import java.util.LinkedHashMap;
import java.util.Map;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.file.FileWatcher;
import com.fiw.synapse.AppliedSynapse;

import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.ConfigValue;

/** The mod's real server config as the running server has it open. Nothing here is written to the file. */
final class ConfigFile {
	private static boolean ignored;

	/** Every value by its section and name, such as {@code ring.battery}. */
	static Map<String, ConfigValue<Object>> values() {
		ModConfig config = ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.SERVER).stream()
				.filter(candidate -> candidate.getModId().equals(AppliedSynapse.MOD_ID)).findFirst().orElseThrow();
		Map<String, ConfigValue<Object>> found = new LinkedHashMap<>();
		collect(((ForgeConfigSpec) config.getSpec()).getValues(), found);
		return found;
	}

	@SuppressWarnings("unchecked")
	private static void collect(UnmodifiableConfig section, Map<String, ConfigValue<Object>> found) {
		section.valueMap().forEach((name, value) -> {
			if (value instanceof UnmodifiableConfig inner) {
				collect(inner, found);
			} else {
				ConfigValue<Object> leaf = (ConfigValue<Object>) value;
				found.put(String.join(".", leaf.getPath()), leaf);
			}
		});
	}

	/** Runs something with other values, all in one tick, so that no other test sees them. */
	static void with(Map<String, Object> changes, Runnable action) {
		ignoreTheFile();
		Map<String, ConfigValue<Object>> values = values();
		Map<String, Object> before = new LinkedHashMap<>();
		changes.keySet().forEach(name -> before.put(name, values.get(name).get()));
		try {
			changes.forEach((name, value) -> values.get(name).set(value));
			action.run();
		} finally {
			before.forEach((name, value) -> values.get(name).set(value));
		}
	}

	/** Forge writes each value to the file and reads it back on another thread, which may be a value too late. */
	private static synchronized void ignoreTheFile() {
		if (ignored) {
			return;
		}
		ignored = true;
		ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.SERVER).stream()
				.filter(config -> config.getModId().equals(AppliedSynapse.MOD_ID))
				.forEach(config -> FileWatcher.defaultInstance().removeWatch(config.getFullPath().toAbsolutePath()));
	}

	private ConfigFile() {
	}
}
