package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.card.RegulatorScreen;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.client.security.CommunitySettingsScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.EmitterContent;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.Item;

/**
 * A device with a number on its screen, for two players who have that screen open together.
 *
 * @param open what a player does after the device's own screen opened to get to the number
 */
record DuoNumbers(String name, Supplier<? extends Item> part, Class<? extends Screen> first,
		Class<? extends Screen> screen, Consumer<TestClient> open) {
	static final List<DuoNumbers> ALL = List.of(
			new DuoNumbers("emitter", EmitterContent.item, AnalogLevelEmitterScreen.class, AnalogLevelEmitterScreen.class,
					test -> {
					}),
			new DuoNumbers("watchdog", WatchdogContent.item, CraftingWatchdogScreen.class, CraftingWatchdogScreen.class,
					test -> {
					}),
			new DuoNumbers("community", CommunityContent.item, CommunityTerminalScreen.class, CommunitySettingsScreen.class,
					test -> ScreenChecks.press(test, "gui.applied_synapse.community_terminal.settings")),
			new DuoNumbers("regulator", BusContent.exportBus, RuleBusScreen.class, RegulatorScreen.class,
					test -> ScreenChecks.press(test, "gui.applied_synapse.rule_bus.edit_regulator")));

	/** Opens the screen with the number, from the world. */
	void enter(TestClient test) {
		ScreenChecks.openByUse(test, first);
		open.accept(test);
		test.waitClient(screen.getSimpleName(), () -> screen.isInstance(test.minecraft.gui.screen()));
		test.waitTicks(10);
	}

	/** Types the number and leaves the field, which is when every one of these screens has to have sent it. */
	void set(TestClient test, String number) {
		PartScreenScenario.fill(test, 0, number);
		test.input.clickAt(3, 3);
	}

	void sees(TestClient test, Meeting meeting, String number) {
		meeting.expect(name + ": " + number + ", set by the other player",
				() -> ScreenChecks.fields(test).getFirst().getValue().equals(number));
	}
}
