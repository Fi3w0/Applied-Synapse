package com.fiw.synapse.client.config;

import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.config.ConfigBuilder;
import com.fiw.synapse.config.ConfigWrites;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client config file of the ME HUD: the visor, the notices, and where the numbers sit. */
public final class HudConfig {
	public static ForgeConfigSpec define() {
		HudSettings defaults = HudSettings.DEFAULT;
		ForgeConfigSpec.Builder builder = new ConfigBuilder();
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
		ForgeConfigSpec spec = builder.build();
		HudSettings.current = () -> spec.isLoaded()
				? new HudSettings(replace.get(), popups.get(), panels.get(), compass.get(), beacons.get())
				: defaults;
		HudSettings.saveReplaceVanilla = value -> {
			if (spec.isLoaded()) {
				ConfigWrites.change(() -> replace.set(value));
			}
		};
		HudSettings.savePanels = value -> {
			if (spec.isLoaded()) {
				ConfigWrites.change(() -> panels.set(value));
			}
		};
		return spec;
	}

	private HudConfig() {
	}
}
