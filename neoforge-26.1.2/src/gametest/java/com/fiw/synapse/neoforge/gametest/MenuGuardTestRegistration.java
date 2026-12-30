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

/** Hardening round 4: several players and the Security Station on screens that are not AE2's. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class MenuGuardTestRegistration {
	/** Keeps the sibling networks from touching each other. */
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("menus_follow_trust_and_lockdown", MenuGuardTests::screensFollowTrustAndLockdown);
		TESTS.put("menus_community_log_reach", MenuGuardTests::communityLogNeedsReach);
		TESTS.put("menus_follow_long_reach", MenuGuardTests::screensFollowLongReach);
		TESTS.put("menus_spectator_cannot_edit_rules", MenuGuardTests::spectatorCannotEditRules);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "menu_guard", TESTS, 600, PADDING);
	}

	private MenuGuardTestRegistration() {
	}
}
