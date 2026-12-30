package com.fiw.synapse.neoforge.gametest;

import java.util.LinkedHashMap;
import java.util.Map;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.fiw.synapse.AppliedSynapse;

import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;

/** The mod's real server config as the running server has it open. Nothing here is written to the file. */
final class ConfigFile {
	/** Every value by its section and name, such as {@code ring.battery}. */
	static Map<String, ConfigValue<Object>> values() {
		ModConfig config = ModConfigs.getModConfigs(AppliedSynapse.MOD_ID).stream()
				.filter(candidate -> candidate.getType() == ModConfig.Type.SYNCED).findFirst().orElseThrow();
		Map<String, ConfigValue<Object>> found = new LinkedHashMap<>();
		collect(((ModConfigSpec) config.getSpec()).getValues(), found);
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

	private ConfigFile() {
	}
}
