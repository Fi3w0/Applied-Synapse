package com.fiw.synapse.neoforge.clienttest;

import static com.fiw.synapse.neoforge.clienttest.CyberHudScenario.command;

import java.util.List;
import java.util.Locale;

import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.CraftDonePayload;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;

/**
 * A worn ring's HUD beside a crowd: more potion effects than fit beside the compass, four boss bars, and
 * health in the hundreds. {@link HudChecks} fails the pictures where a text lies on any of them.
 */
final class HudCrowdScenario implements ClientScenario {
	/** The window Minecraft starts with, and the smallest one. */
	private static final List<int[]> WINDOWS = List.of(new int[] { 854, 480 }, new int[] { 640, 480 });
	private static final List<String> GOOD = List.of("speed", "haste", "strength", "regeneration", "resistance",
			"night_vision", "fire_resistance", "water_breathing");
	private static final List<String> BAD = List.of("slowness", "weakness", "mining_fatigue", "unluck", "hunger");

	@Override
	public String name() {
		return "hud_crowd";
	}

	@Override
	public void run(TestClient test) {
		int width = test.client(() -> test.minecraft.getWindow().getWidth());
		int height = test.client(() -> test.minecraft.getWindow().getHeight());
		CyberHudScenario.wear(test);
		command(test, "gamerule minecraft:show_advancement_messages false");
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		test.waitTicks(100);
		test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
		test.input.hold(InputConstants.KEY_LALT, true);
		try {
			for (int[] window : WINDOWS) {
				SmallWindowScenario.resize(test, window[0], window[1]);
				for (HudSettings.Panels panels : HudSettings.Panels.values()) {
					if (HudSettings.current.get().panels() != panels) {
						CyberHudScenario.panels(test, panels);
					}
					pictures(test, window[0] + "_" + panels.name().toLowerCase(Locale.ROOT));
				}
			}
		} finally {
			test.input.hold(InputConstants.KEY_LALT, false);
			CyberHudScenario.panels(test, HudSettings.Panels.CORNERS);
			SmallWindowScenario.resize(test, width, height);
		}
	}

	private static void pictures(TestClient test, String name) {
		effects(test, GOOD);
		test.screenshot("effects_" + name);
		effects(test, BAD);
		test.screenshot("bad_effects_" + name);
		for (int i = 1; i <= 4; i++) {
			command(test, "bossbar add test:boss" + i + " \"Raid of the wither number " + i + "\"",
					"bossbar set test:boss" + i + " players @s");
		}
		test.waitTicks(5);
		test.screenshot("bosses_effects_" + name);
		command(test, "effect clear @s");
		test.onServer(server -> CraftDonePayload.send(PartRig.player(server), RingScenario.accessPoint(server).getGrid(),
				new GenericStack(AEItemKey.of(AEItems.LOGIC_PROCESSOR.asItem()), 64)));
		test.waitTicks(12);
		test.screenshot("bosses_notice_" + name);
		for (int i = 1; i <= 4; i++) {
			command(test, "bossbar remove test:boss" + i);
		}
		command(test, "attribute @s minecraft:max_health base set 1000", "attribute @s minecraft:max_absorption base set 200",
				"effect give @s minecraft:instant_health 1 20 true", "effect give @s minecraft:absorption 60 24 true");
		test.waitTicks(100);
		test.screenshot("health_" + name);
		command(test, "effect clear @s", "attribute @s minecraft:max_health base set 20");
		test.waitTicks(5);
	}

	private static void effects(TestClient test, List<String> effects) {
		for (String effect : effects) {
			command(test, "effect give @s minecraft:" + effect + " 600");
		}
		test.waitTicks(5);
	}
}
