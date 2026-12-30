package com.fiw.synapse;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.resources.ResourceLocation;

import appeng.api.parts.IPartModel;
import appeng.api.parts.PartModels;
import appeng.parts.PartModel;

/** The three power/channel states of an AE2 cable part, baked once when its item is registered. */
public record PartAppearance(IPartModel offline, IPartModel powered, IPartModel active) {
	private static final Set<ResourceLocation> LAYERS = new HashSet<>();

	/** Register every layer before AE2 freezes its model list, even if no part has been placed yet. */
	public static void register() {
		for (String bus : new String[] { "import_bus", "export_bus", "storage_bus" }) {
			bus(bus);
		}
		for (String terminal : new String[] { "emitter_terminal", "community_terminal" }) {
			terminal(terminal);
		}
		for (String emitter : new String[] { "crafting_watchdog", "analog_level_emitter" }) {
			emitter(emitter + "_off");
			emitter(emitter + "_on");
		}
		plane();
		PartModels.registerModels(LAYERS);
	}

	public IPartModel select(boolean power, boolean channel) {
		return !power ? offline : channel ? active : powered;
	}

	public static PartAppearance bus(String name) {
		String base = "ae2:part/" + name + "_base";
		String core = "applied_synapse:part/rule_" + name + "_core_";
		String lamp = "ae2:part/" + name + "_";
		return new PartAppearance(model(base, core + "off", lamp + "off"),
				model(base, core + "off", lamp + "on"), model(base, core + "on", lamp + "has_channel"));
	}

	public static PartAppearance terminal(String name) {
		String base = "ae2:part/display_base";
		String screen = "applied_synapse:part/" + name;
		return new PartAppearance(model(base, screen + "_off", "ae2:part/display_status_off"),
				model(base, screen + "_on", "ae2:part/display_status_on"),
				model(base, screen + "_on", "ae2:part/display_status_has_channel"));
	}

	public static PartAppearance emitter(String name) {
		String body = "applied_synapse:part/" + name;
		return new PartAppearance(model(body, "ae2:part/level_emitter_status_off"),
				model(body, "ae2:part/level_emitter_status_on"), model(body, "ae2:part/level_emitter_status_has_channel"));
	}

	public static PartAppearance plane() {
		String front = "applied_synapse:part/harvesting_plane";
		return new PartAppearance(model("ae2:part/transition_plane_off", front),
				model("ae2:part/transition_plane_on", front), model("ae2:part/transition_plane_has_channel", front + "_on"));
	}

	private static IPartModel model(String... names) {
		var layers = Arrays.stream(names).map(ResourceLocation::parse).toList();
		LAYERS.addAll(layers);
		return new PartModel(layers);
	}
}
