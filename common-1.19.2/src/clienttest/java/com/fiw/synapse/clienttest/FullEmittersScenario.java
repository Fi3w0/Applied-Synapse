package com.fiw.synapse.clienttest;

import com.fiw.synapse.core.UnitAmount;
import com.fiw.synapse.client.DeviceMarker;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;
import appeng.parts.AEBasePart;
import appeng.parts.automation.StorageLevelEmitterPart;
import appeng.util.SettingsFrom;

/**
 * The ME Emitter Terminal with eight emitters, one of them an Analog Level Emitter with long
 * bounds and a long name. Saving a name after the window changed size must keep the name, and
 * saving one bound must not touch the other.
 */
final class FullEmittersScenario implements ClientScenario {
	private static final BlockPos FIRST = PartRig.CABLE.east();
	private static final long HUGE = 123_456_789_012_345_678L;

	@Override
	public String name() {
		return "emitter_terminal_full";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(FullEmittersScenario::build);
		test.waitServer("the terminal on the network", server -> PartRig.part(server).getGridNode() != null
				&& PartRig.part(server).getGridNode().isActive());
		test.waitTicks(20);
		test.input.click(TestInput.RIGHT);
		test.waitClient("eight emitters", () -> test.minecraft.screen instanceof EmitterTerminalScreen screen
				&& screen.getMenu().snapshot().get().entries().size() == 8);

		// The analog emitter is named "A...", so it is the first row.
		ScreenChecks.clickPanel(test, 100, 38 + 9);
		test.waitTicks(5);
		test.input.move(1, 1);
		test.screenshot("analog_selected");
		PartScreenScenario.fill(test, 2, "5");
		ScreenChecks.press(test, "gui.applied_synapse.emitter_terminal.save");
		test.waitServer("lower bound 5", server -> analog(server).lower() == 5);
		long upper = test.server(server -> analog(server).upper());
		test.check(upper == HUGE, "saving the lower bound changed the upper one to " + upper);

		// A name typed, the window changed, then saved.
		PartScreenScenario.fill(test, 1, "Analog stock");
		test.rebuildScreen();
		ScreenChecks.press(test, "gui.applied_synapse.emitter_terminal.save");
		test.waitTicks(20);
		String name = test.server(server -> name(analog(server)));
		test.check(name.equals("Analog stock"), "typed a name, resized, saved: the emitter is called '" + name + "'");

		// The largest amount is one character longer in buckets. A new name must not send a cut number along.
		test.onServer(server -> {
			analog(server).getConfig().setStack(0, new GenericStack(AEFluidKey.of(Fluids.WATER), 1));
			analog(server).setBounds(5, Long.MAX_VALUE);
		});
		test.waitClient("the largest amount of water", () -> ScreenChecks.fields(test).get(3).getValue()
				.startsWith(UnitAmount.show(Long.MAX_VALUE, AEFluidKey.AMOUNT_BUCKET)));
		PartScreenScenario.fill(test, 1, "Analog tank");
		ScreenChecks.press(test, "gui.applied_synapse.emitter_terminal.save");
		test.waitServer("the new name", server -> name(analog(server)).equals("Analog tank"));
		test.waitTicks(5);
		long kept = test.server(server -> analog(server).upper());
		test.check(kept == Long.MAX_VALUE, "a new name changed the upper bound to " + kept);
		test.onServer(server -> analog(server).getConfig().setStack(0, null));

		// Everything checked, one threshold for all.
		ScreenChecks.press(test, "gui.applied_synapse.emitter_terminal.select_all");
		PartScreenScenario.fill(test, 4, "64*10");
		test.waitTicks(2);
		test.input.move(1, 1);
		test.screenshot("all_checked");
		String apply = test.client(() -> net.minecraft.client.resources.language.I18n
				.get("gui.applied_synapse.emitter_terminal.bulk_apply", 8));
		ScreenChecks.press(test, apply);
		test.waitServer("640 everywhere", server -> analog(server).upper() == 640
				&& emitter(server, 1).getReportingValue() == 640 && emitter(server, 7).getReportingValue() == 640);

		// The fields follow the bulk change: saving now must not put the old bound back.
		test.waitClient("640 in the upper field", () -> ScreenChecks.fields(test).get(3).getValue().equals("640"));
		// A right click on a row shows that emitter in the world.
		int[] row = test.client(() -> {
			var screen = (EmitterTerminalScreen) test.minecraft.screen;
			return new int[] { Panel.left(screen) + 100, Panel.top(screen) + 38 + 9 };
		});
		test.input.move(row[0], row[1]);
		test.waitTicks(20);
		test.screenshot("row_tip");
		test.input.click(TestInput.RIGHT);
		test.waitClient("the emitter outlined", () -> test.minecraft.screen == null
				&& pos(0).equals(DeviceMarker.shown()));
		test.waitTicks(5);
		test.screenshot("shown");
	}

	private static void build(MinecraftServer server) {
		var level = server.overworld();
		PartRig.build(server, TerminalContent.emitterTerminal);
		for (int i = 0; i < 8; i++) {
			if (i % 2 == 0) {
				PartHelper.setPart(level, pos(i), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			}
			if (i > 0) {
				var part = PartHelper.setPart(level, pos(i), side(i), null, AEParts.LEVEL_EMITTER.asItem());
				part.setReportingValue(i * 1000L);
				part.getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1));
			}
		}
		var analog = (AnalogLevelEmitterPart) PartHelper.setPart(level, pos(0), side(0), null,
				(appeng.api.parts.IPartItem<?>) EmitterContent.item.get());
		analog.setBounds(HUGE - 1, HUGE);
		var named = new ItemStack(analog.getPartItem());
		named.setHoverName(Component.literal("A very long name for the iron farm by the river"));
		analog.importSettings(SettingsFrom.DISMANTLE_ITEM, named.getTag(), null);
	}

	private static BlockPos pos(int i) {
		return FIRST.east(i / 2);
	}

	private static Direction side(int i) {
		return i % 2 == 0 ? Direction.SOUTH : Direction.NORTH;
	}

	private static AnalogLevelEmitterPart analog(MinecraftServer server) {
		return (AnalogLevelEmitterPart) PartHelper.getPart(server.overworld(), pos(0), side(0));
	}

	private static StorageLevelEmitterPart emitter(MinecraftServer server, int i) {
		return (StorageLevelEmitterPart) PartHelper.getPart(server.overworld(), pos(i), side(i));
	}

	private static String name(AEBasePart part) {
		return part.hasCustomInventoryName() ? part.getCustomInventoryName().getString() : "";
	}
}
