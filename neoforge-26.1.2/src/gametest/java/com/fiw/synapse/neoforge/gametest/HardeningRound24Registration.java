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

/** Hardening round 24: gaps against DOCUMENTATION.md. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound24Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden24_security_station_machine_placer_no_owner",
				HardeningRound24SecurityP2PTests::securityStationMachinePlacerNoOwner);
		TESTS.put("harden24_p2p_card_bound_right_click_non_network",
				HardeningRound24SecurityP2PTests::p2pCardBoundRightClickNonNetwork);
		TESTS.put("harden24_rule_filter_removed_default_component",
				HardeningRound24SecurityP2PTests::ruleFilterRemovedDefaultComponent);
		TESTS.put("harden24_stock_keeper_tooltip_not_stuck_while_crafting",
				HardeningRound24TooltipWrenchTests::stockKeeperTooltipNotStuckWhileCrafting);
		TESTS.put("harden24_rule_import_bus_tooltip_network_refused",
				HardeningRound24TooltipWrenchTests::ruleImportBusTooltipNetworkRefused);
		TESTS.put("harden24_wrench_stock_keeper_collects_speed_cards",
				HardeningRound24TooltipWrenchTests::wrenchStockKeeperCollectsSpeedCards);
		TESTS.put("harden24_ring_refresh_unpowered_and_link_target",
				HardeningRound24RingMenuTests::ringRefreshUnpoweredAndLinkTarget);
		TESTS.put("harden24_totem_cooldown_resync_on_respawn",
				HardeningRound24RingMenuTests::totemCooldownResyncOnRespawn);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round24", TESTS, 600, PADDING);
	}

	private HardeningRound24Registration() {
	}
}
