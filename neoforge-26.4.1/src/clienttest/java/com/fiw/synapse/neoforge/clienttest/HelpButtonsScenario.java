package com.fiw.synapse.neoforge.clienttest;

import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.terminal.TerminalContent;

import appeng.client.gui.widgets.OpenGuideButton;
import appeng.core.definitions.AEParts;

import guideme.internal.screen.GuideScreen;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** The question mark of every AE2-style screen opens that device's own page, and Escape comes back. */
final class HelpButtonsScenario implements ClientScenario {
	@Override
	public String name() {
		return "help_buttons";
	}

	@Override
	public void run(TestClient test) {
		part(test, BusContent.importBus, "rule_buses");
		part(test, BusContent.exportBus, "rule_buses");
		part(test, BusContent.storageBus, "rule_buses");
		part(test, FarmingContent.plane.get()::asItem, "harvesting_plane");
		part(test, EmitterContent.item, "analog_level_emitter");
		part(test, WatchdogContent.item, "crafting_watchdog");
		part(test, TerminalContent.emitterTerminal, "emitter_terminal");
		part(test, CommunityContent.item, "community_terminal");
		block(test, StockContent.block.get(), "stock_keeper");
		block(test, CraftingQueueContent.block.get(), "crafting_queue");
		card(test, new ItemStack(FilterContent.item.get()), "rule_filter");
		card(test, new ItemStack(CardContent.regulator.get()), "regulator_card");
		PartRig.swap(test, AEParts.ME_P2P_TUNNEL::asItem);
		ItemStack manager = new ItemStack(P2PContent.managerCard.get());
		test.onServer(server -> P2PManagerCardItem.setBinding(manager,
				new GridLink(server.overworld().dimension(), PartRig.CABLE)));
		card(test, manager, "p2p_manager_card");
	}

	private static void part(TestClient test, Supplier<? extends Item> part, String page) {
		PartRig.swap(test, part);
		help(test, page);
	}

	private static void block(TestClient test, Block block, String page) {
		test.onServer(server -> server.overworld().setBlockAndUpdate(PartRig.CABLE, block.defaultBlockState()));
		help(test, page);
	}

	private static void card(TestClient test, ItemStack card, String page) {
		test.onServer(server -> PartRig.hold(server, card));
		help(test, page);
	}

	private static void help(TestClient test, String page) {
		ScreenChecks.openByUse(test, AbstractContainerScreen.class);
		var ours = test.client(() -> test.minecraft.gui.screen());
		int[] at = test.client(() -> ours.children().stream().filter(OpenGuideButton.class::isInstance)
				.map(AbstractWidget.class::cast).filter(button -> button.isVisible()).findFirst()
				.map(button -> new int[] { button.getX() + 8, button.getY() + 8 })
				.orElseThrow(() -> new AssertionError("no help button for " + page)));
		test.input.clickAt(at[0], at[1]);
		test.waitClient("the page " + page, () -> test.minecraft.gui.screen() instanceof GuideScreen guide
				&& AppliedSynapse.id(page + ".md").equals(guide.getCurrentPageId()));
		test.input.key(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
		test.waitClient("the screen of " + page + " again", () -> test.minecraft.gui.screen() == ours);
		ScreenChecks.close(test);
	}
}
