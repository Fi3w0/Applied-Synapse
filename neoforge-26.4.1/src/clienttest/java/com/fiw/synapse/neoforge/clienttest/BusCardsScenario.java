package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.card.RegulatorScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.filter.FilterContent;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import appeng.client.gui.widgets.TabButton;

/**
 * From the screen of a working bus: open the installed Rule Filter, add a rule, go back, open the
 * Regulator Card, and type a limit that reaches the bus only when it is whole.
 */
final class BusCardsScenario implements ClientScenario {
	@Override
	public String name() {
		return "rule_bus_cards";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> PartRig.build(server, BusContent.exportBus));
		test.waitServer("the bus on the network", server -> PartRig.part(server).getGridNode() != null
				&& PartRig.part(server).getGridNode().isActive());
		test.onServer(server -> {
			bus(server).getUpgrades().addItems(new ItemStack(FilterContent.item.get()));
			bus(server).getUpgrades().addItems(new ItemStack(CardContent.regulator.get()));
		});
		test.waitTicks(10);
		test.input.click(TestInput.RIGHT);
		waitBus(test);

		ScreenChecks.press(test, "gui.applied_synapse.rule_bus.edit_filter");
		test.waitClient("the Rule Filter", () -> test.minecraft.gui.screen() instanceof RuleFilterScreen);
		test.waitTicks(5);
		PartScreenScenario.type(test, 0, "#c:ingots");
		test.waitServer("a rule in the bus", server -> bus(server).installedFilter().rules().rules().size() == 1);
		test.waitClient("the rule on the screen", () -> test.minecraft.gui.screen() instanceof RuleFilterScreen screen
				&& screen.getMenu().filter().rules().size() == 1);
		shoot(test, "filter");
		back(test);
		waitBus(test);
		test.waitClient("one rule on the bus screen",
				() -> ((RuleBusScreen) test.minecraft.gui.screen()).getMenu().ruleCount == 1);

		ScreenChecks.press(test, "gui.applied_synapse.rule_bus.edit_regulator");
		test.waitClient("the Regulator Card", () -> test.minecraft.gui.screen() instanceof RegulatorScreen);
		test.waitClient("its number", () -> ScreenChecks.fields(test).getFirst().getValue().equals("64"));
		PartScreenScenario.fill(test, 0, "5");
		test.waitTicks(10);
		test.check(test.server(server -> bus(server).regulatorLimit()) == 64, "a half typed limit reached the bus");
		test.input.type("00");
		shoot(test, "regulator");
		back(test);
		test.waitServer("a limit of 500", server -> bus(server).regulatorLimit() == 500);
		waitBus(test);
		shoot(test, "bus");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}

	private static void waitBus(TestClient test) {
		test.waitClient("the bus screen", () -> test.minecraft.gui.screen() instanceof RuleBusScreen);
		test.waitTicks(5);
	}

	/** AE2's tab in the corner is the only tab of the two card screens. */
	private static void back(TestClient test) {
		int[] at = test.client(() -> test.minecraft.gui.screen().children().stream().filter(TabButton.class::isInstance)
				.map(AbstractWidget.class::cast)
				.map(tab -> new int[] { tab.getX() + 10, tab.getY() + 10 })
				.findFirst().orElseThrow(() -> new AssertionError("no way back to the bus")));
		test.input.clickAt(at[0], at[1]);
	}

	private static void shoot(TestClient test, String name) {
		test.input.move(1, 1);
		test.waitTicks(2);
		test.screenshot(name);
		ScreenChecks.insideWindow(test);
	}

	private static RuleExportBusPart bus(MinecraftServer server) {
		return (RuleExportBusPart) PartRig.part(server);
	}
}
