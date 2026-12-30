package com.fiw.synapse.neoforge.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.gametest.framework.GameTestHelper;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Hardening round 20: AE2 menu packets, Holo Terminal reach, forged emitter sides and part placement bypasses. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound20Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden20_ae2_packets_upgrade_theft", HardeningRound20MenuTests::ae2PacketsUpgradeTheft);
		TESTS.put("harden20_ae2_packets_community_and_held", HardeningRound20MenuTests::ae2PacketsCommunityAndHeld);
		TESTS.put("harden20_holo_terminal_reach_and_toggle", HardeningRound20MenuTests::holoTerminalReachAndToggle);
		TESTS.put("harden20_craft_confirm_removed_and_far", HardeningRound20AccessTests::craftConfirmRemovedAndFar);
		TESTS.put("harden20_forged_emitter_side_and_priority_toggle",
				HardeningRound20AccessTests::forgedEmitterSideAndPriorityToggle);
		TESTS.put("harden20_part_placement_bypass_grass_and_ctrl",
				HardeningRound20AccessTests::partPlacementBypassGrassAndCtrl);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round20", TESTS, 600, PADDING);
	}

	private HardeningRound20Registration() {
	}
}
