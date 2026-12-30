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

/** Game tests of the ME Ring, its cards and the Charging Pylon. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class RingTestRegistration {
	/** Room around each test: rings check a 16 block access point range, so tests stay well apart. */
	private static final int PADDING = 48;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("ring_link", RingTests::linkAndRange);
		TESTS.put("ring_battery_cards", RingTests::batteryAndCards);
		TESTS.put("ring_idle_cost", RingTests::idleCostAndNoPower);
		TESTS.put("ring_menu", RingTests::menuSlots);
		TESTS.put("ring_menu_shift_click", RingTests::menuShiftClick);
		TESTS.put("ring_recipes", RingTests::recipes);
		TESTS.put("ring_inventory_slot", RingSlotTests::inventorySlot);
		TESTS.put("ring_held_and_saved", RingSlotTests::heldAndSaved);
		TESTS.put("ring_auto_feed", RingCardTests::autoFeed);
		TESTS.put("ring_food_modes", FoodCardTests::modes);
		TESTS.put("ring_food_protection", FoodCardTests::protection);
		TESTS.put("ring_food_list", FoodCardTests::list);
		TESTS.put("ring_food_page", FoodCardTests::pageInRing);
		TESTS.put("ring_food_page_in_hand", FoodCardTests::pageInHand);
		TESTS.put("ring_arrow_supply", RingCardTests::arrowSupply);
		TESTS.put("ring_totem_backup", RingCardTests::totemBackup);
		TESTS.put("ring_totem_deadly_damage", TotemBackupTests::deadlyDamage);
		TESTS.put("ring_totem_beside_shield", TotemBackupTests::besideShield);
		TESTS.put("ring_totem_after_cooldown", TotemBackupTests::afterCooldown);
		TESTS.put("ring_totem_waits_and_stops", TotemBackupTests::waitsAndStops);
		TESTS.put("ring_rocket_supply", RingCardTests::rocketSupply);
		TESTS.put("ring_quick_deposit", RingCardTests::quickDeposit);
		TESTS.put("ring_quick_deposit_answers", RingCardTests::quickDepositAnswers);
		TESTS.put("ring_recharge", RingCardTests::recharge);
		TESTS.put("ring_terminal_slots", RingTerminalTests::slots);
		TESTS.put("ring_signal_card", RingTerminalTests::signalCard);
		TESTS.put("ring_terminal_works", RingTerminalTests::terminalWorks);
		TESTS.put("ring_terminal_out_of_range", RingTerminalTests::terminalOutOfRange);
		TESTS.put("ring_terminal_curios", RingTerminalTests::inCurios);
		TESTS.put("ring_terminal_key", RingTerminalTests::key);
		TESTS.put("ring_terminal_recharge", RingTerminalTests::rechargesBoth);
		TESTS.put("ring_death_grave_drops", RingDeathTests::graveTakesDrops);
		TESTS.put("ring_death_grave_drops_full", RingDeathTests::graveTakesDropsWhenFull);
		TESTS.put("ring_death_grave_inventory", RingDeathTests::graveTakesInventory);
		TESTS.put("ring_death_called_off", RingDeathTests::deathCalledOff);
		TESTS.put("ring_overflow", RingHelperCardTests::overflow);
		TESTS.put("ring_loadout", RingHelperCardTests::loadout);
		TESTS.put("ring_lamplighter", RingHelperCardTests::lamplighter);
		TESTS.put("ring_waypoints", RingExtraTests::waypoints);
		TESTS.put("ring_team_marks", RingExtraTests::teamMarks);
		TESTS.put("ring_curios", RingExtraTests::curiosSlot);
		TESTS.put("ring_lockdown", RingExtraTests::remoteLockdown);
		TESTS.put("ring_hud_problems", RingExtraTests::hudProblemCount);
		TESTS.put("ring_aim_devices", RingAimTests::devices);
		TESTS.put("ring_aim_crops", RingAimTests::crops);
		TESTS.put("charging_pylon", RingExtraTests::pylon);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "ring", TESTS, 600, PADDING);
	}

	private RingTestRegistration() {
	}
}
