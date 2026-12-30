package com.fiw.synapse.neoforge.clienttest;

import java.util.Set;

import com.mojang.blaze3d.platform.InputConstants;

import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;

import appeng.core.definitions.AEBlocks;

/** A player right-clicks an ME Crafting Queue on a powered network and its screen fits the window. */
final class CraftingQueueScenario implements ClientScenario {
	private static final BlockPos QUEUE = new BlockPos(0, 100, 0);

	@Override
	public String name() {
		return "crafting_queue";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(CraftingQueueScenario::build);
		test.waitTicks(40);
		test.input.click(TestInput.RIGHT);
		test.waitClient("CraftingQueueScreen", () -> test.minecraft.gui.screen() instanceof CraftingQueueScreen);
		test.waitTicks(10);
		ScreenChecks.insideWindow(test);
		test.input.move(1, 1);
		test.screenshot("open");
		// Without patterns there is nothing on the left to pick.
		RuleStatesScenario.expect(test,
				net.minecraft.network.chat.Component.translatable("gui.applied_synapse.crafting_queue.patterns_hint"));
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}

	private static void build(MinecraftServer server) {
		var level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(QUEUE.offset(-3, -1, -2), QUEUE.offset(3, -1, 4))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(QUEUE.west(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(QUEUE, CraftingQueueContent.block.get().defaultBlockState());
		// Eyes 1.62 up, two blocks south of the block's middle: look slightly down, north.
		PartRig.player(server).teleportTo(level, QUEUE.getX() + 0.5, QUEUE.getY(), QUEUE.getZ() + 2.5, Set.of(),
				180.0F, 30.0F, true);
	}
}
