package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.UUID;

import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.security.StationMenu;
import com.fiw.synapse.security.StationView;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockStatus;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.parts.p2p.P2PTunnelPart;

/**
 * States of the machine screens a tidy network never shows: a Stock Keeper without a channel, a second
 * Security Station, crafts in the log that ended, a visitor's Community Terminal, a watchdog whose job
 * never started, and a tunnel whose input is gone.
 */
final class MachineStatesScenario implements ClientScenario {
	private static final String LONG_NAME = "ANameOf16Letters";

	@Override
	public String name() {
		return "machine_states";
	}

	@Override
	public void run(TestClient test) {
		noChannel(test);
		stations(test);
		community(test);
		watchdog(test);
		tunnels(test);
	}

	/** More than eight devices without a controller: none of them has a channel. */
	private static void noChannel(TestClient test) {
		test.onServer(server -> {
			PartRig.build(server, AEParts.TERMINAL::asItem);
			var level = server.overworld();
			level.setBlockAndUpdate(PartRig.CABLE, StockContent.block.get().defaultBlockState());
			for (int i = 0; i < 9; i++) {
				level.setBlockAndUpdate(PartRig.CABLE.offset(1 + i % 3, i / 3, 0),
						AEBlocks.INTERFACE.block().defaultBlockState());
			}
			var keeper = (StockKeeperBlockEntity) level.getBlockEntity(PartRig.CABLE);
			keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
			keeper.setRuleOptions(0, new RuleOptions(false, false, 5000, true));
		});
		test.waitTicks(20);
		ScreenChecks.openByUse(test, StockKeeperScreen.class);
		test.waitClient("no channel", () -> ((StockKeeperScreen) test.minecraft.gui.screen()).getMenu().status()
				== StockStatus.NO_CHANNEL);
		ScreenChecks.shoot(test, "stock_no_channel");
		RuleStatesScenario.expect(test, Component.translatable("gui.applied_synapse.stock_keeper.no_channel"));
		int[] button = test.client(() -> test.minecraft.gui.screen().children().stream()
				.filter(com.fiw.synapse.client.ae.IconAction.class::isInstance)
				.map(net.minecraft.client.gui.components.AbstractWidget.class::cast).filter(widget -> widget.isVisible())
				.map(widget -> new int[] { widget.getX() + 6, widget.getY() + 6 }).findFirst().orElseThrow());
		test.input.move(button[0], button[1]);
		test.screenshot("stock_delete_tip");
		RuleStatesScenario.expect(test, Component.translatable("gui.applied_synapse.stock_keeper.delete"));
		ScreenChecks.close(test);
		test.onServer(server -> BlockPos.betweenClosed(PartRig.CABLE.offset(0, 0, 0), PartRig.CABLE.offset(3, 2, 0))
				.forEach(pos -> server.overworld().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())));
	}

	/** The station placed first guards; the other says that it only stands by. */
	private static void stations(TestClient test) {
		test.onServer(server -> PartRig.build(server, AEParts.TERMINAL::asItem));
		for (BlockPos pos : List.of(PartRig.CABLE.west().above(), PartRig.CABLE)) {
			test.onServer(server -> {
				server.overworld().setBlockAndUpdate(pos, SecurityContent.block.get().defaultBlockState());
				((SecurityStationBlockEntity) server.overworld().getBlockEntity(pos)).placedBy(PartRig.player(server));
			});
			// Which one was placed first is a matter of time.
			test.waitTicks(20);
		}
		ScreenChecks.openByUse(test, StationScreen.class);
		test.waitClient("a station that stands by", () -> ((StationScreen) test.minecraft.gui.screen()).getMenu().view()
				.status() == SecurityStationBlockEntity.Status.STANDBY);
		test.waitTicks(15);
		for (var status : List.of(SecurityStationBlockEntity.Status.STANDBY, SecurityStationBlockEntity.Status.OFFLINE)) {
			test.client(() -> show((StationScreen) test.minecraft.gui.screen(), status));
			test.waitTicks(3);
			String name = status.name().toLowerCase(java.util.Locale.ROOT);
			ScreenChecks.shoot(test, "station_" + name);
			RuleStatesScenario.expect(test,
					Component.translatable("gui.applied_synapse.security_station.status." + name));
			RuleStatesScenario.expect(test,
					Component.translatable("gui.applied_synapse.security_station.owner", LONG_NAME));
		}
		ScreenChecks.close(test);
		test.onServer(server -> server.overworld().removeBlock(PartRig.CABLE.west().above(), false));
	}

	private static void show(StationScreen screen, SecurityStationBlockEntity.Status status) {
		StationView now = screen.getMenu().view();
		try {
			var set = StationMenu.class.getDeclaredMethod("setView", StationView.class);
			set.setAccessible(true);
			set.invoke(screen.getMenu(),
					new StationView(status, false, LONG_NAME, now.trusted(), now.online(), crafts()));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** One craft in each state it can end in, by the longest name. */
	private static List<LogEntry<AEKey>> crafts() {
		return java.util.stream.Stream.of(LogEntry.CraftState.REQUESTED, LogEntry.CraftState.FINISHED,
				LogEntry.CraftState.CANCELLED)
				.map(state -> new LogEntry<AEKey>(System.currentTimeMillis(), UUID.randomUUID(), LONG_NAME,
						LogEntry.Action.CRAFT, AEItemKey.of(Items.CUT_COPPER_STAIRS.waxed().weathered()), 9_999_999, state,
						UUID.randomUUID()))
				.toList();
	}

	/** The owner is a manager without limits, so a visitor's view is set on the client. */
	private static void community(TestClient test) {
		PartRig.swap(test, CommunityContent.item);
		ScreenChecks.openByUse(test, CommunityTerminalScreen.class);
		test.waitClient("the owner's view", () -> ((CommunityTerminalScreen) test.minecraft.gui.screen()).getMenu().mayManage);
		test.client(() -> ((CommunityTerminalScreen) test.minecraft.gui.screen()).getMenu().mayManage = false);
		test.waitTicks(3);
		ScreenChecks.shoot(test, "community_visitor");
		test.check(!ScreenChecks.active(test, "gui.applied_synapse.community_terminal.settings"),
				"a visitor sees the settings tab");
		ScreenChecks.press(test, "gui.applied_synapse.community_terminal.log");
		test.waitClient("the log", () -> test.minecraft.gui.screen() instanceof CommunityLogScreen);
		test.waitTicks(10);
		long most = 9_999_999;
		for (boolean total : new boolean[] { true, false }) {
			test.client(() -> ((CommunityLogScreen) test.minecraft.gui.screen()).getMenu().view = new CommunityLogMenu.View(
					crafts(), total ? 0 : most, total ? most : 0, most, true));
			test.waitTicks(2);
			String name = total ? "limit_total" : "limit_item";
			ScreenChecks.shoot(test, "community_" + name);
			RuleStatesScenario.expect(test,
					Component.translatable("gui.applied_synapse.community_terminal." + name, most, most));
		}
		ScreenChecks.close(test);
	}

	private static void watchdog(TestClient test) {
		PartRig.swap(test, WatchdogContent.item);
		ScreenChecks.openByUse(test, CraftingWatchdogScreen.class);
		RuleStatesScenario.expect(test, Component.translatable("gui.applied_synapse.crafting_watchdog.every_job"));
		int[] slot = test.client(() -> {
			var watched = ((CraftingWatchdogScreen) test.minecraft.gui.screen()).getMenu()
					.getSlots(appeng.menu.SlotSemantics.CONFIG).getFirst();
			return new int[] { watched.x + 8, watched.y + 8 };
		});
		String tip = Component.translatable("gui.applied_synapse.crafting_watchdog.slot_tip").getString();
		test.check(HoverChecks.at(test, slot[0], slot[1]).replace(" ", "").equals(tip.replace(" ", "")),
				"the empty slot does not say what goes in it");
		test.client(() -> {
			var menu = ((CraftingWatchdogScreen) test.minecraft.gui.screen()).getMenu();
			menu.running = 128;
			menu.job = new GenericStack(AEItemKey.of(Items.CUT_COPPER_STAIRS.waxed().weathered()), 1);
			menu.waitingFor = null;
			menu.waitedSeconds = 1_234_567;
			menu.stuck = true;
		});
		test.waitTicks(2);
		ScreenChecks.shoot(test, "watchdog_no_push");
		RuleStatesScenario.expect(test, Component.translatable("gui.applied_synapse.crafting_watchdog.no_push"));
		RuleStatesScenario.expect(test, Component.literal("14d 6h"));
		test.client(() -> ((CraftingWatchdogScreen) test.minecraft.gui.screen()).getMenu().waitedSeconds = 35_999);
		test.waitTicks(2);
		RuleStatesScenario.expect(test, Component.literal("9h 59m"));
		ScreenChecks.close(test);
	}

	/** An output whose input was taken away, and a search that finds nothing. */
	private static void tunnels(TestClient test) {
		PartRig.swap(test, AEParts.REDSTONE_P2P_TUNNEL::asItem);
		test.onServer(server -> {
			ItemStack card = new ItemStack(P2PContent.managerCard.get());
			P2PManagerCardItem.setBinding(card, new GridLink(server.overworld().dimension(), PartRig.CABLE));
			PartRig.hold(server, card);
		});
		test.waitTicks(10);
		ScreenChecks.openByUse(test, P2PManagerScreen.class);
		test.waitClient("the tunnel", () -> ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().entries()
				.size() == 1);
		ScreenChecks.clickPanel(test, 150, 38 + 9);
		PartScreenScenario.fill(test, 2, "BEEF");
		ScreenChecks.press(test, "gui.applied_synapse.p2p_manager.set_output");
		test.waitServer("an output without an input", server -> ((P2PTunnelPart<?>) PartRig.part(server)).isOutput());
		test.waitTicks(20);
		ScreenChecks.shoot(test, "p2p_no_input");
		RuleStatesScenario.expect(test, Component.translatable("gui.applied_synapse.p2p_manager.link.no_input"));
		PartScreenScenario.fill(test, 0, "zzz");
		test.waitTicks(3);
		ScreenChecks.shoot(test, "p2p_no_match");
		RuleStatesScenario.expect(test, Component.translatable("gui.applied_synapse.p2p_manager.empty"));
		ScreenChecks.close(test);
	}
}
