package com.fiw.synapse.clienttest;

import java.util.List;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.parts.AEBasePart;

/**
 * AE2's confirm screen on a network with a Crafting Queue and no crafting CPU: the start button
 * reads "Queue" and clicking it puts the job in the queue.
 */
final class CraftConfirmScenario implements ClientScenario {
	private static final BlockPos PROVIDER = PartRig.CABLE.east();
	private static final BlockPos QUEUE = PartRig.CABLE.above();

	@Override
	public String name() {
		return "craft_confirm";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(CraftConfirmScenario::build);
		test.waitTicks(60);
		test.onServer(CraftConfirmScenario::open);
		test.waitClient("CraftConfirmScreen", () -> test.minecraft.screen instanceof CraftConfirmScreen);
		String label = net.minecraft.client.resources.language.I18n.get("gui.applied_synapse.crafting_queue.enqueue");
		test.waitClient("the queue button", () -> button(test, label) != null && button(test, label).active);
		test.input.move(1, 1);
		test.screenshot("confirm");
		int[] middle = test.client(() -> {
			AbstractWidget button = button(test, label);
			return new int[] { button.getX() + button.getWidth() / 2, button.getY() + button.getHeight() / 2 };
		});
		test.input.clickAt(middle[0], middle[1]);
		test.waitServer("the job in the queue", server -> server.overworld().getBlockEntity(QUEUE)
				instanceof CraftingQueueBlockEntity queue && queue.queue().size() == 1);
	}

	private static AbstractWidget button(TestClient test, String label) {
		return test.minecraft.screen.children().stream()
				.filter(AbstractWidget.class::isInstance)
				.map(AbstractWidget.class::cast)
				.filter(widget -> widget.getMessage().getString().equals(label))
				.findFirst().orElse(null);
	}

	private static void build(MinecraftServer server) {
		var level = server.overworld();
		PartRig.build(server, AEParts.CRAFTING_TERMINAL::asItem);
		level.setBlockAndUpdate(QUEUE, CraftingQueueContent.block.get().defaultBlockState());
		level.setBlockAndUpdate(PROVIDER, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
		((PatternProviderBlockEntity) level.getBlockEntity(PROVIDER)).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(
						stacks(new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1)),
						stacks(new GenericStack(AEItemKey.of(Items.STONE), 1))));
	}

	private static void open(MinecraftServer server) {
		var drive = (DriveBlockEntity) server.overworld().getBlockEntity(PartRig.CABLE.west());
		drive.getMainNode().getGrid().getStorageService().getInventory()
				.insert(AEItemKey.of(Items.COBBLESTONE), 64, Actionable.MODULATE, IActionSource.empty());
		var player = PartRig.player(server);
		var host = (AEBasePart) PartRig.part(server);
		MenuOpener.open(CraftConfirmMenu.TYPE, player, MenuLocators.forPart(host));
		((CraftConfirmMenu) player.containerMenu).planJob(AEItemKey.of(Items.STONE), 2,
				CalculationStrategy.REPORT_MISSING_ITEMS);
	}

	private static GenericStack[] stacks(GenericStack... stacks) {
		return stacks;
	}
}
