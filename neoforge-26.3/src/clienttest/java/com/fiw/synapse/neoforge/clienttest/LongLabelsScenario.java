package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.parts.PartHelper;
import appeng.core.definitions.AEParts;

/**
 * The fullest states of screens whose labels grow with their content: a Rule bus with both
 * cards and an Emitter Terminal with an emitter to list. Only screenshots; look at them.
 */
final class LongLabelsScenario implements ClientScenario {
	@Override
	public String name() {
		return "long_labels";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> PartRig.build(server, BusContent.exportBus));
		test.waitServer("the bus on the network", server -> PartRig.part(server).getGridNode() != null
				&& PartRig.part(server).getGridNode().isActive());
		test.onServer(server -> {
			var upgrades = ((RuleExportBusPart) PartRig.part(server)).getUpgrades();
			upgrades.addItems(new ItemStack(FilterContent.item.get()));
			upgrades.addItems(new ItemStack(CardContent.regulator.get()));
		});
		test.waitTicks(10);
		test.input.click(TestInput.RIGHT);
		test.waitClient("the bus screen", () -> test.minecraft.gui.screen() instanceof RuleBusScreen);
		test.waitTicks(10);
		test.input.move(1, 1);
		test.screenshot("bus_with_cards");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);

		test.onServer(server -> {
			PartRig.build(server, TerminalContent.emitterTerminal);
			PartHelper.setPart(server.overworld(), PartRig.CABLE, Direction.WEST.getClockWise(), null,
					AEParts.LEVEL_EMITTER.get());
		});
		test.waitTicks(20);
		test.input.click(TestInput.RIGHT);
		test.waitClient("the Emitter Terminal", () -> test.minecraft.gui.screen() instanceof EmitterTerminalScreen);
		test.waitTicks(10);
		test.input.move(1, 1);
		test.screenshot("emitter_row");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}
}
