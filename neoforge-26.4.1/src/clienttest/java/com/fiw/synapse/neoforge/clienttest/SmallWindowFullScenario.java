package com.fiw.synapse.neoforge.clienttest;

import java.util.UUID;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.card.RegulatorScreen;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunitySettingsScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.filter.FilterContent;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.core.definitions.AEItems;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What {@link SmallWindowScenario} leaves out at 320 by 240 GUI pixels: the other screens, the panel
 * AE2's Network Tool adds beside the card slots, and every kind of rule in the Rule Filter.
 */
final class SmallWindowFullScenario implements ClientScenario {
	private static final String FILTER = "gui.applied_synapse.rule_filter.kind.";

	@Override
	public String name() {
		return "small_window_full";
	}

	@Override
	public void run(TestClient test) {
		int width = test.client(() -> test.minecraft.getWindow().getWidth());
		int height = test.client(() -> test.minecraft.getWindow().getHeight());
		try {
			SmallWindowScenario.resize(test, 640, 480);
			PartRig.swap(test, EmitterContent.item);
			SmallWindowScenario.look(test, "analog_level_emitter", AnalogLevelEmitterScreen.class);
			PartRig.swap(test, WatchdogContent.item);
			SmallWindowScenario.look(test, "crafting_watchdog", CraftingWatchdogScreen.class);
			community(test);

			test.onServer(server -> PartRig.player(server).getInventory().setItem(9, AEItems.NETWORK_TOOL.stack()));
			PartRig.swap(test, BusContent.storageBus);
			SmallWindowScenario.look(test, "bus_network_tool", RuleBusScreen.class);
			PartRig.swap(test, FarmingContent.plane.get()::asItem);
			SmallWindowScenario.look(test, "plane_network_tool", HarvestPlaneScreen.class);
			test.onServer(server -> PartRig.player(server).getInventory().setItem(9, ItemStack.EMPTY));

			test.onServer(server -> PartRig.hold(server, new ItemStack(CardContent.regulator.get())));
			SmallWindowScenario.look(test, "regulator", RegulatorScreen.class);
			test.onServer(server -> PartRig.hold(server, new ItemStack(FilterContent.item.get())));
			test.waitTicks(20);
			ScreenChecks.openByUse(test, RuleFilterScreen.class);
			for (RuleKind kind : new RuleKind[] { RuleKind.TAG, RuleKind.ITEM, RuleKind.MOD, RuleKind.ENCHANTED,
					RuleKind.DAMAGED, RuleKind.UNSTACKABLE, RuleKind.COMPONENT, RuleKind.POTION }) {
				ScreenChecks.shoot(test, "filter_" + kind.id());
				ScreenChecks.press(test, FILTER + kind.id());
			}
			ScreenChecks.close(test);
		} finally {
			SmallWindowScenario.resize(test, width, height);
		}
	}

	private static void community(TestClient test) {
		PartRig.swap(test, CommunityContent.item);
		test.onServer(server -> {
			for (int i = 0; i < 20; i++) {
				((CommunityTerminalPart) PartRig.part(server)).record(LogEntry.<AEKey>move(System.currentTimeMillis(),
						UUID.randomUUID(), "ANameOf16Letters", LogEntry.Action.TAKE, AEItemKey.of(Items.COBBLESTONE), 64));
			}
		});
		test.waitTicks(20);
		ScreenChecks.openByUse(test, CommunityTerminalScreen.class);
		ScreenChecks.press(test, "gui.applied_synapse.community_terminal.settings");
		test.waitClient("the settings", () -> test.minecraft.gui.screen() instanceof CommunitySettingsScreen);
		test.waitTicks(10);
		ScreenChecks.shoot(test, "community_settings");
		ScreenChecks.close(test);
		ScreenChecks.openByUse(test, CommunityTerminalScreen.class);
		ScreenChecks.press(test, "gui.applied_synapse.community_terminal.log");
		test.waitClient("the log", () -> test.minecraft.gui.screen() instanceof CommunityLogScreen);
		test.waitTicks(10);
		ScreenChecks.shoot(test, "community_log");
		ScreenChecks.close(test);
	}
}
