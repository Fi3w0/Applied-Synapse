package com.fiw.synapse.neoforge.clienttest;

import java.util.function.Supplier;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.terminal.TerminalContent;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * The screens in the smallest space Minecraft gives a player: 320 by 240 GUI pixels,
 * which a 640 by 480 window has at GUI scale 2 and half of a 1080p monitor has at scale 3.
 */
final class SmallWindowScenario implements ClientScenario {
	@Override
	public String name() {
		return "small_window";
	}

	@Override
	public void run(TestClient test) {
		int width = test.client(() -> test.minecraft.getWindow().getWidth());
		int height = test.client(() -> test.minecraft.getWindow().getHeight());
		test.onServer(server -> {
			Supplier<Item> cable = () -> appeng.core.definitions.AEParts.TERMINAL.asItem();
			PartRig.build(server, cable);
			server.overworld().setBlockAndUpdate(PartRig.CABLE, Blocks.AIR.defaultBlockState());
			PartRig.player(server).getInventory().setItem(9, AEItems.SPEED_CARD.stack());
			server.overworld().setBlockAndUpdate(PartRig.CABLE, StockContent.block.get().defaultBlockState());
		});
		test.waitTicks(20);
		test.input.click(TestInput.RIGHT);
		test.waitClient("the Stock Keeper", () -> test.minecraft.gui.screen() instanceof StockKeeperScreen);
		try {
			resize(test, 640, 480);
			// A Speed Card goes in by hand: the moved slot is the one the server knows.
			int[] card = test.client(() -> {
				var menu = ((StockKeeperScreen) test.minecraft.gui.screen()).getMenu();
				var from = menu.slots.stream().filter(slot -> slot.getItem().is(AEItems.SPEED_CARD.asItem())).findFirst()
						.orElseThrow();
				var into = menu.getSlots(appeng.menu.SlotSemantics.UPGRADE).getFirst();
				return new int[] { from.x + 8, from.y + 8, into.x + 8, into.y + 8 };
			});
			ScreenChecks.clickPanel(test, card[0], card[1]);
			ScreenChecks.clickPanel(test, card[2], card[3]);
			test.waitServer("the card in the keeper", server -> server.overworld().getBlockEntity(PartRig.CABLE)
					instanceof StockKeeperBlockEntity keeper
					&& keeper.getUpgrades().getInstalledUpgrades(AEItems.SPEED_CARD.asItem()) == 1);
			test.input.move(1, 1);
			test.screenshot("stock_keeper");
			ScreenChecks.insideWindow(test);
			close(test);

			// The painted screens are wider than this; their frame may be cut, what they hold may not.
			test.input.key(InputConstants.KEY_N);
			test.waitClient("the ring screen", () -> test.minecraft.gui.screen() instanceof RingScreen);
			test.waitTicks(20);
			test.screenshot("ring");
			ScreenChecks.contentInWindow(test);
			close(test);
			test.onServer(server -> {
				server.overworld().setBlockAndUpdate(PartRig.CABLE,
						SecurityContent.block.get().defaultBlockState());
				((SecurityStationBlockEntity) server.overworld().getBlockEntity(PartRig.CABLE))
						.placedBy(PartRig.player(server));
			});
			test.waitTicks(20);
			test.input.click(TestInput.RIGHT);
			test.waitClient("the station screen", () -> test.minecraft.gui.screen() instanceof StationScreen);
			test.waitTicks(20);
			test.input.move(1, 1);
			test.screenshot("station");
			ScreenChecks.contentInWindow(test);
			close(test);

			test.onServer(server -> server.overworld().setBlockAndUpdate(PartRig.CABLE,
					CraftingQueueContent.block.get().defaultBlockState()));
			look(test, "crafting_queue", CraftingQueueScreen.class);
			PartRig.swap(test, TerminalContent.emitterTerminal);
			look(test, "emitter_terminal", EmitterTerminalScreen.class);
			PartRig.swap(test, BusContent.exportBus);
			look(test, "rule_bus", RuleBusScreen.class);
			PartRig.swap(test, FarmingContent.plane.get()::asItem);
			look(test, "harvesting_plane", HarvestPlaneScreen.class);
			PartRig.swap(test, CommunityContent.item);
			look(test, "community_terminal", CommunityTerminalScreen.class);

			PartRig.swap(test, AEParts.ME_P2P_TUNNEL::asItem);
			test.onServer(server -> {
				ItemStack manager = new ItemStack(P2PContent.managerCard.get());
				P2PManagerCardItem.setBinding(manager, new GridLink(server.overworld().dimension(), PartRig.CABLE));
				PartRig.hold(server, manager);
			});
			look(test, "p2p_manager", P2PManagerScreen.class);
			test.onServer(server -> PartRig.hold(server, new ItemStack(FilterContent.item.get())));
			look(test, "rule_filter", RuleFilterScreen.class);
		} finally {
			resize(test, width, height);
		}
	}

	static void look(TestClient test, String name, Class<? extends Screen> screen) {
		test.waitTicks(20);
		ScreenChecks.openByUse(test, screen);
		ScreenChecks.shoot(test, name);
		close(test);
	}

	private static void close(TestClient test) {
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}

	static void resize(TestClient test, int width, int height) {
		test.client(() -> test.minecraft.getWindow().setWindowed(width, height));
		test.waitClient("a window of " + width + " by " + height,
				() -> test.minecraft.getWindow().getWidth() == width
						&& test.minecraft.getWindow().getHeight() == height
						&& (test.minecraft.gui.screen() == null
								|| test.minecraft.gui.screen().width == test.minecraft.getWindow().getGuiScaledWidth()));
		test.waitTicks(5);
	}
}
