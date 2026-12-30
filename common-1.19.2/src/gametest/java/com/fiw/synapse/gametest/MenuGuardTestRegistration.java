package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 4: several players and the Security Station on screens that are not AE2's. */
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

	static void tests() {
		TestSuite.tests("menu_guard", TESTS, 600, PADDING);
	}

	private MenuGuardTestRegistration() {
	}
}
