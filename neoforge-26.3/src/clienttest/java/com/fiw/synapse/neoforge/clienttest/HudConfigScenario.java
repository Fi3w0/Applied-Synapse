package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.hud.HudEvents;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.hud.HudSettings.BeaconsMode;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.Waypoint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;

/** The client config the guide names: each value is its own setting, and popups, compass and beacons go away. */
final class HudConfigScenario implements ClientScenario {
	/** In front of the wearer, who looks north. */
	private static final Waypoint MILL = new Waypoint("Old mill", GlobalPos.of(Level.OVERWORLD, new BlockPos(0, 100, -14)));
	private static final Waypoint FARM = new Waypoint("Iron farm", GlobalPos.of(Level.OVERWORLD, new BlockPos(-6, 100, -14)));

	@Override
	public String name() {
		return "hud_config";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		test.onServer(RingScenario::equip);
		test.waitClient("the ring online", () -> RingView.status().status() == RingStatus.ONLINE
				&& RingView.bootElapsed() < 0);
		String wrong = test.client(HudConfigScenario::wiring);
		test.check(wrong.isEmpty(), wrong);
		test.waitClient("no popup left", () -> HudEvents.showing() == null);

		waypoints(test, MILL);
		test.waitClient("the popup of the waypoint", () -> HudEvents.showing() != null);
		test.waitClient("no popup left", () -> HudEvents.showing() == null);
		test.check(test.client(() -> HudChecks.showsPart(test, MILL.name())), "the compass does not name the waypoint");
		test.screenshot("all_on");

		try {
			test.client(() -> {
				values().get("hud.popups").set(false);
				values().get("hud.compass").set(false);
				values().get("hud.world_beacons").set(BeaconsMode.OFF);
			});
			waypoints(test, MILL, FARM);
			test.waitClient("the second waypoint", () -> RingView.status().waypoints().size() == 2);
			for (int i = 0; i < 20; i++) {
				test.waitTicks(1);
				var popup = test.client(HudEvents::showing);
				test.check(popup == null, "popups are off, yet " + popup);
			}
			test.check(!test.client(() -> HudChecks.showsPart(test, MILL.name())), "the compass is off and names the waypoint");
			test.screenshot("all_off");
		} finally {
			test.client(() -> values().values().forEach(value -> value.set(value.getDefault())));
		}
	}

	private static Map<String, ConfigValue<Object>> values() {
		ModConfig config = ModConfigs.getModConfigs(AppliedSynapse.MOD_ID).stream()
				.filter(candidate -> candidate.getType() == ModConfig.Type.CLIENT).findFirst().orElseThrow();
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

	/** What is wrong when each value is changed alone, or an empty text. */
	private static String wiring() {
		Map<String, Supplier<Object>> settings = new LinkedHashMap<>();
		settings.put("hud.replace_vanilla", () -> HudSettings.current.get().replaceVanilla());
		settings.put("hud.popups", () -> HudSettings.current.get().popups());
		settings.put("hud.panels", () -> HudSettings.current.get().panels());
		settings.put("hud.compass", () -> HudSettings.current.get().compass());
		settings.put("hud.world_beacons", () -> HudSettings.current.get().beacons());
		var values = values();
		if (!values.keySet().equals(settings.keySet())) {
			return "the client config has " + values.keySet();
		}
		List<String> wrong = new ArrayList<>();
		values.forEach((name, value) -> {
			Object before = value.get();
			Object changed = switch (before) {
				case Boolean flag -> !flag;
				case HudSettings.Panels panels -> panels.other();
				default -> BeaconsMode.ALWAYS;
			};
			Map<String, Object> expected = new LinkedHashMap<>();
			settings.forEach((other, setting) -> expected.put(other, setting.get()));
			expected.put(name, changed);
			value.set(changed);
			settings.forEach((other, setting) -> {
				if (!setting.get().equals(expected.get(other))) {
					wrong.add(name + " set to " + changed + " makes " + other + " " + setting.get());
				}
			});
			value.set(before);
		});
		return String.join("; ", wrong);
	}

	private static void waypoints(TestClient test, Waypoint... waypoints) {
		test.onServer(server -> {
			ItemStack ring = RingScenario.worn(server).copy();
			MeRingItem.setWaypoints(ring, List.of(waypoints));
			RingContent.slot.set(PartRig.player(server), ring);
		});
	}
}
