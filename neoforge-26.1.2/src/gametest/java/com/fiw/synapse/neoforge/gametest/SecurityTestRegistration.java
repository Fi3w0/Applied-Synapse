package com.fiw.synapse.neoforge.gametest;

import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.gametest.framework.GameTestHelper;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Game tests of the security group: station, Community Terminal and Encrypted Storage Cell. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class SecurityTestRegistration {
	private static final Map<String, Consumer<GameTestHelper>> BLAST =
			Map.of("security_theft_blast", CellTheftTests::survivesBlasts);
	private static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
			Map.entry("security_stranger_cannot_open", SecurityTests::strangerCannotOpen),
			Map.entry("security_renamed_members", SecurityTests::renamedMembersShowNewName),
			Map.entry("security_unguarded_is_open", SecurityTests::unguardedNetworkIsOpen),
			Map.entry("security_stranger_cable_cut", SecurityTests::strangerCableIsCut),
			Map.entry("security_terminal_logged", SecurityTests::terminalActionsAreLogged),
			Map.entry("security_craft_logged", CraftHistoryTests::playerCraftIsLogged),
			Map.entry("security_machine_craft_not_logged", CraftHistoryTests::machineCraftIsNotLogged),
			Map.entry("security_door_trusted_only", NetworkDoorTests::onlyTrustedPlayersMoveItems),
			Map.entry("security_door_wireless_drop", NetworkDoorTests::strangersTerminalTakesNothing),
			Map.entry("security_door_community_open", NetworkDoorTests::communityTerminalStaysOpen),
			Map.entry("security_door_subnet_open", NetworkDoorTests::networkBehindAStorageBusStaysOpen),
			Map.entry("security_door_monitor_logged", NetworkDoorTests::conversionMonitorIsLogged),
			Map.entry("community_only_public", CommunityTests::onlyPublicItems),
			Map.entry("community_daily_limits", CommunityTests::dailyLimits),
			Map.entry("security_theft_hopper", CellTheftTests::strangersHopperRefused),
			Map.entry("security_theft_own_hopper", CellTheftTests::ownersHopperWorks),
			Map.entry("security_theft_minecart", CellTheftTests::cartTakesNothing),
			Map.entry("encrypted_cell_opens_for_owner", EncryptedCellTests::opensForOwner),
			Map.entry("encrypted_cell_locked_for_others", EncryptedCellTests::lockedForOthers),
			Map.entry("encrypted_cell_keeps_changes", EncryptedCellTests::keepsChangesWhenPulled),
			Map.entry("encrypted_cell_seal_and_unseal", EncryptedCellTests::sealAndUnseal),
			Map.entry("encrypted_cell_fluid_and_io_port", EncryptedCellTests::fluidCellAndIoPortLocked));

	/** These build further from the middle, so they need more room. */
	private static final Map<String, Consumer<GameTestHelper>> LINKS = Map.of(
			"security_link_trusted_cable", LinkRestoreTests::trustedCableJoins,
			"security_link_trusted_part", LinkRestoreTests::trustedPartJoins,
			"security_link_station_broken", LinkRestoreTests::brokenStationLetsCablesJoin,
			"security_link_both_agree", LinkRestoreTests::bothStationsHaveToAgree,
			"security_link_quantum_bridge", LinkRestoreTests::trustedQuantumBridgeJoins);

	private static final Map<String, Consumer<GameTestHelper>> ALONE = Map.of(
			"security_link_switched_off", LinkRestoreTests::switchedOffStationLetsCablesJoin);

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
		TestSuite.functions(event, BLAST);
		TestSuite.functions(event, LINKS);
		TestSuite.functions(event, ALONE);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "security", TESTS, 600, 0);
		// Its TNT would reach the tests next door.
		TestSuite.tests(event, "security_blast", BLAST, 600, 0);
		TestSuite.tests(event, "security_links", LINKS, 600, 8);
		TestSuite.tests(event, "security_switch", ALONE, 600, 0);
	}

	private SecurityTestRegistration() {
	}
}
