package com.fiw.synapse.neoforge.clienttest;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockStatus;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEParts;

/** The network loses its power while a screen of ours is open: the screen says so and stays tidy. */
final class OfflineScreensScenario implements ClientScenario {
	@Override
	public String name() {
		return "screens_offline";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> {
			PartRig.build(server, AEParts.TERMINAL::asItem);
			server.overworld().setBlockAndUpdate(PartRig.CABLE, StockContent.block.get().defaultBlockState());
			((StockKeeperBlockEntity) server.overworld().getBlockEntity(PartRig.CABLE)).setRuleItem(0,
					AEItemKey.of(Items.IRON_INGOT));
		});
		look(test, "stock_keeper", StockKeeperScreen.class,
				() -> ((StockKeeperScreen) test.minecraft.gui.screen()).getMenu().status() == StockStatus.ONLINE);

		test.onServer(server -> {
			PartRig.build(server, AEParts.TERMINAL::asItem);
			server.overworld().setBlockAndUpdate(PartRig.CABLE,
					CraftingQueueContent.block.get().defaultBlockState());
		});
		look(test, "crafting_queue", CraftingQueueScreen.class,
				() -> ((CraftingQueueScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().online());

		test.onServer(server -> {
			server.overworld().setBlockAndUpdate(PartRig.CABLE, Blocks.AIR.defaultBlockState());
			PartRig.build(server, TerminalContent.emitterTerminal);
		});
		look(test, "emitter_terminal", EmitterTerminalScreen.class,
				() -> ((EmitterTerminalScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().online());

		String offline = Component.translatable("tooltip.applied_synapse.stock_keeper.offline").getString();
		test.onServer(server -> PartRig.build(server, WatchdogContent.item));
		look(test, "crafting_watchdog", CraftingWatchdogScreen.class, () -> !LayoutChecks.uncut(test, offline));
		test.onServer(server -> {
			PartRig.build(server, EmitterContent.item);
			((AnalogLevelEmitterPart) PartRig.part(server)).getConfig().setStack(0,
					new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1));
		});
		look(test, "analog_level_emitter", AnalogLevelEmitterScreen.class, () -> !LayoutChecks.uncut(test, offline));

		test.onServer(server -> {
			PartRig.build(server, AEParts.ME_P2P_TUNNEL::asItem);
			ItemStack card = new ItemStack(P2PContent.managerCard.get());
			P2PManagerCardItem.setBinding(card, new GridLink(server.overworld().dimension(), PartRig.CABLE));
			PartRig.lookAt(server, -60.0F);
			PartRig.player(server).getInventory().setSelectedSlot(0);
			PartRig.player(server).getInventory().setItem(0, card);
		});
		look(test, "p2p_manager", P2PManagerScreen.class,
				() -> ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().online());
	}

	private static void look(TestClient test, String name, Class<? extends Screen> screen, BooleanSupplier online) {
		test.waitTicks(30);
		ScreenChecks.openByUse(test, screen);
		test.waitClient(name + " online", online);
		test.onServer(server -> server.overworld().setBlockAndUpdate(PartRig.CABLE.west(2),
				Blocks.AIR.defaultBlockState()));
		test.waitClient(name + " offline", () -> !online.getAsBoolean());
		ScreenChecks.shoot(test, name);
		ScreenChecks.close(test);
	}
}
