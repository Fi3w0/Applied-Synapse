package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 12: multiplayer menus, permissions, forged packets and removed blocks. */
final class HardeningPermissionsRegistration {
	/** Keeps sibling test networks from merging or competing for channels. */
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden12_replaced_block_and_card_dupe", HardeningPermissionsTests::replacedBlockAndCardDupe);
		TESTS.put("harden12_stock_keeper_stale_row_edit", HardeningPermissionsTests::stockKeeperStaleRowEdit);
		TESTS.put("harden12_part_menus_reach_remove_spectator_guard",
				HardeningPermissionsTests::partMenusReachRemoveSpectatorGuard);
		TESTS.put("harden12_station_and_security_access", HardeningPacketTests::stationAndSecurityAccess);
		TESTS.put("harden12_forged_packets_and_held_menus", HardeningPacketTests::forgedPacketsAndHeldMenus);
		TESTS.put("harden12_community_craft_race", HardeningPacketTests::communityCraftRace);
	}

	static void tests() {
		TestSuite.tests("hardening_permissions", TESTS, 600, PADDING);
	}

	private HardeningPermissionsRegistration() {
	}
}
