package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.hud.CyberHud;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.ring.RingView;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * Next to AppleSkin the food pane shows saturation and what the held food restores, and nothing is
 * drawn where vanilla's bars were. Needs {@code CLIENTTEST_ARGS=-Paddons=appleskin}.
 */
final class AppleSkinScenario implements ClientScenario {
	@Override
	public String name() {
		return "apple_skin";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		CyberHudScenario.wear(test);
		CyberHudScenario.command(test, "gamerule minecraft:show_advancement_messages false");
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		test.check(HudSettings.foodDetails, "AppleSkin is not loaded");
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.getFoodData().setFoodLevel(9);
			player.getFoodData().setSaturation(4);
			player.getInventory().setSelectedSlot(0);
		});
		test.waitTicks(80);
		test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
		test.screenshot("hungry");
		CyberHudScenario.command(test, "item replace entity @s hotbar.0 with minecraft:cooked_beef 8");
		test.waitTicks(20);
		test.screenshot("steak");
		test.input.key(InputConstants.KEY_H);
		test.waitClient("the visor off", () -> !HudSettings.current.get().replaceVanilla());
		test.waitTicks(10);
		test.screenshot("vanilla");
		test.input.key(InputConstants.KEY_H);
		test.waitClient("the visor on", CyberHud::replacesVanilla);
	}
}
