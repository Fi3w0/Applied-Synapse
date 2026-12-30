package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.PriorityBoundHost;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.client.bus.RuleBusScreen;

import appeng.client.gui.implementations.PriorityScreen;
import appeng.client.gui.widgets.TabButton;
import appeng.helpers.IPriorityHost;

import net.minecraft.client.gui.components.AbstractWidget;

/**
 * The corner button of the Rule Storage Bus opens AE2's priority screen, the number typed there
 * reaches the bus, and the button there leads back. The bound of the other two is typed on our screen.
 */
final class BusPriorityScenario implements ClientScenario {
	@Override
	public String name() {
		return "bus_priority";
	}

	@Override
	public void run(TestClient test) {
		PartRig.swap(test, BusContent.storageBus);
		thereAndBack(test, 7, "storage");
		ScreenChecks.close(test);

		PartRig.swap(test, BusContent.importBus);
		ScreenChecks.openByUse(test, RuleBusScreen.class);
		test.check(ScreenChecks.fields(test).stream().noneMatch(field -> field.isVisible()),
				"a number to type while the bound is off");
		ScreenChecks.press(test, "gui.applied_synapse.rule_bus.bound_off");
		test.waitServer("the bound on", server -> ((PriorityBoundHost) PartRig.part(server)).boundEnabled());
		test.waitClient("the number to type", () -> ScreenChecks.fields(test).getFirst().isVisible());
		PartScreenScenario.type(test, 0, "-20");
		test.waitServer("a bound below zero",
				server -> ((IPriorityHost) PartRig.part(server)).getPriority() == -20);
		PartScreenScenario.type(test, 0, "1234567");
		test.waitClient("the bound on the screen", () -> {
			RuleBusMenu menu = ((RuleBusScreen) test.minecraft.gui.screen()).getMenu();
			return menu.boundState == RuleBusMenu.BOUND_ON && menu.bound == 1_234_567;
		});
		ScreenChecks.shoot(test, "bound_on");
		ScreenChecks.press(test, test.client(() -> test.minecraft.gui.screen().children().stream()
				.filter(appeng.client.gui.widgets.AECheckbox.class::isInstance).map(AbstractWidget.class::cast)
				.findFirst().orElseThrow().getMessage().getString()));
		test.waitServer("the bound off", server -> !((PriorityBoundHost) PartRig.part(server)).boundEnabled());
		ScreenChecks.close(test);
	}

	private static void thereAndBack(TestClient test, int priority, String name) {
		ScreenChecks.openByUse(test, RuleBusScreen.class);
		// Until a filter is in, the storage behind the bus is not on the network.
		RuleStatesScenario.expect(test,
				net.minecraft.network.chat.Component.translatable("gui.applied_synapse.rule_bus.no_filter_storage"));
		tab(test);
		test.waitClient("the priority screen", () -> test.minecraft.gui.screen() instanceof PriorityScreen);
		test.waitTicks(5);
		PartScreenScenario.fill(test, 0, Integer.toString(priority));
		ScreenChecks.shoot(test, "priority_" + name);
		test.waitServer("priority " + priority,
				server -> ((IPriorityHost) PartRig.part(server)).getPriority() == priority);
		tab(test);
		test.waitClient("our screen again", () -> test.minecraft.gui.screen() instanceof RuleBusScreen);
		test.waitTicks(5);
	}

	/** Clicks the button in the corner: there is one on each of the two screens. */
	private static void tab(TestClient test) {
		int[] at = test.client(() -> test.minecraft.gui.screen().children().stream().filter(TabButton.class::isInstance)
				.map(AbstractWidget.class::cast).filter(button -> button.isVisible() && button.active).findFirst()
				.map(button -> new int[] { button.getX() + 10, button.getY() + 10 }).orElseThrow());
		test.input.clickAt(at[0], at[1]);
	}
}
