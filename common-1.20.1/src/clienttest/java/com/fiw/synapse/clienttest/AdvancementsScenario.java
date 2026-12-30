package com.fiw.synapse.clienttest;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.milestone.Milestone;

import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;

/** The mod's advancements tab with every goal reached, and the chat message and popup of one. */
final class AdvancementsScenario implements ClientScenario {
	@Override
	public String name() {
		return "advancements";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> Milestone.PUFFERFISH.reach(PartRig.player(server)));
		test.waitTicks(25);
		test.screenshot("toast");
		CyberHudScenario.command(test, "advancement grant @s from applied_synapse:main/root");
		test.waitTicks(20);
		test.client(() -> {
			var advancements = test.minecraft.player.connection.getAdvancements();
			advancements.setSelectedTab(advancements.getAdvancements().get(AppliedSynapse.id("main/root")), true);
			test.minecraft.setScreen(new AdvancementsScreen(advancements));
		});
		test.waitTicks(10);
		test.screenshot("tab");
		test.client(() -> test.minecraft.setScreen(null));
	}
}
