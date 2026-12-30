package com.fiw.synapse.clienttest;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/**
 * An ME Crafting Queue with nine craftables and no CPU: the player picks one, types an amount,
 * changes the GUI size with the number half used, queues it, reorders and cancels.
 */
final class FullQueueScenario implements ClientScenario {
	private static final BlockPos QUEUE = PartRig.CABLE.east();
	private static final BlockPos PROVIDER = PartRig.CABLE.above();
	private static final List<Item> OUTPUTS = List.of(Items.WAXED_WEATHERED_CUT_COPPER_STAIRS, Items.STONE,
			Items.GLASS, Items.BRICK, Items.CHARCOAL, Items.GREEN_DYE, Items.SMOOTH_STONE, Items.TERRACOTTA,
			Items.POPPED_CHORUS_FRUIT);

	@Override
	public String name() {
		return "crafting_queue_full";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(FullQueueScenario::build);
		test.waitServer("nine craftables", server -> queue(server).craftables().size() == OUTPUTS.size());
		test.input.click(TestInput.RIGHT);
		test.waitClient("the queue screen", () -> test.minecraft.screen instanceof CraftingQueueScreen screen
				&& screen.getMenu().snapshot().get().craftables().size() == OUTPUTS.size());

		// The second of the craftables, 12 of it, and the window changes before the click on Queue.
		clickCraftable(test, 1);
		PartScreenScenario.fill(test, 1, "12");
		test.rebuildScreen();
		ScreenChecks.press(test, "gui.applied_synapse.crafting_queue.enqueue");
		test.waitServer("a job of 12", server -> queue(server).queue().size() == 1);
		long amount = test.server(server -> queue(server).queue().get(0).amount());
		test.check(amount == 12, "typed 12, resized, queued " + amount);

		for (int i = 2; i <= 6; i++) {
			clickCraftable(test, i);
			ScreenChecks.press(test, "gui.applied_synapse.crafting_queue.enqueue");
		}
		PartScreenScenario.fill(test, 1, "9999999");
		ScreenChecks.press(test, "gui.applied_synapse.crafting_queue.enqueue");
		test.waitServer("seven jobs", server -> queue(server).queue().size() == 7);

		// The second job goes up one place, then the job now first is cancelled.
		long second = test.server(server -> queue(server).queue().get(1).id());
		ScreenChecks.clickPanel(test, 180, 34 + 18 + 8);
		ScreenChecks.press(test, "gui.applied_synapse.crafting_queue.move_up");
		test.waitServer("the second job first", server -> queue(server).queue().get(0).id() == second);
		test.waitTicks(15);
		test.input.move(1, 1);
		test.screenshot("jobs");
		// The first job cannot go up any more. A search without a hit says so.
		test.check(!ScreenChecks.active(test, "gui.applied_synapse.crafting_queue.move_up"),
				"the first job can still be moved up");
		PartScreenScenario.fill(test, 0, "zzz");
		test.waitTicks(3);
		test.screenshot("no_match");
		ScreenChecks.press(test, "gui.applied_synapse.crafting_queue.cancel");
		test.waitServer("that job gone", server -> queue(server).queue().size() == 6
				&& queue(server).queue().stream().noneMatch(job -> job.id() == second));
		test.input.key(GLFW.GLFW_KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.screen == null);
	}

	/** The grid has six slots of 18 pixels in a row. */
	private static void clickCraftable(TestClient test, int index) {
		ScreenChecks.clickPanel(test, 9 + index % 6 * 18 + 9, 34 + index / 6 * 18 + 9);
	}

	private static void build(MinecraftServer server) {
		var level = server.overworld();
		PartRig.build(server, AEParts.CRAFTING_TERMINAL::asItem);
		level.setBlockAndUpdate(QUEUE, CraftingQueueContent.block.get().defaultBlockState());
		level.setBlockAndUpdate(PROVIDER, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
		var patterns = ((PatternProviderBlockEntity) level.getBlockEntity(PROVIDER)).getLogic().getPatternInv();
		for (Item output : OUTPUTS) {
			patterns.addItems(PatternDetailsHelper.encodeProcessingPattern(
					stacks(new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1)),
					stacks(new GenericStack(AEItemKey.of(output), 1))));
		}
		PartRig.player(server).teleportTo(level, QUEUE.getX() + 0.5, QUEUE.getY(), QUEUE.getZ() + 2.5,
				java.util.Set.of(), 180.0F, 30.0F);
	}

	private static CraftingQueueBlockEntity queue(MinecraftServer server) {
		return (CraftingQueueBlockEntity) server.overworld().getBlockEntity(QUEUE);
	}

	private static GenericStack[] stacks(GenericStack... stacks) {
		return stacks;
	}
}
