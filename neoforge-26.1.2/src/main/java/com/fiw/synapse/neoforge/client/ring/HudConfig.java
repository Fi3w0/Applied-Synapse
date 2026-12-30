package com.fiw.synapse.neoforge.client.ring;

import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.neoforge.ConfigBuilder;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Client config file of the ME HUD: the visor, the notices, and where the numbers sit. */
final class HudConfig {
	static void register(ModContainer container) {
		HudSettings defaults = HudSettings.DEFAULT;
		ModConfigSpec.Builder builder = new ConfigBuilder();
		builder.push("hud");
		var replace = builder.comment("While the ME Ring is worn, show health, food, armour, air, experience, the hotbar and",
				"the crosshair on the ring's visor instead of the vanilla ones. Its key (H) switches it too.")
				.define("replace_vanilla", defaults.replaceVanilla());
		var popups = builder.comment("Show popups for low energy, network problems, intruders, finished crafts and waypoints.")
				.define("popups", defaults.popups());
		var panels = builder.comment("Where the network and supply numbers show: CORNERS is the upper corners, BOTTOM is over",
				"the health and food panes. Its key (Shift+H) switches it too.")
				.defineEnum("panels", defaults.panels());
		var compass = builder.comment("Show the compass with waypoints and team marks.")
				.define("compass", defaults.compass());
		var beacons = builder.comment("World beacons for waypoints, team marks and intrusion alerts.",
				"AUTO shows them when neither FTB Chunks nor JourneyMap is installed.")
				.defineEnum("world_beacons", defaults.beacons());
		builder.pop();
		ModConfigSpec spec = builder.build();
		container.registerConfig(ModConfig.Type.CLIENT, spec);
		HudSettings.current = () -> spec.isLoaded()
				? new HudSettings(replace.get(), popups.get(), panels.get(), compass.get(), beacons.get())
				: defaults;
		HudSettings.saveReplaceVanilla = value -> {
			if (spec.isLoaded()) {
				replace.set(value);
				spec.save();
			}
		};
		HudSettings.savePanels = value -> {
			if (spec.isLoaded()) {
				panels.set(value);
				spec.save();
			}
		};
	}

	private HudConfig() {
	}
}
