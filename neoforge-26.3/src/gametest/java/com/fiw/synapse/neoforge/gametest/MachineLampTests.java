package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.Map;

import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.machine.MachineBlock;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import appeng.core.definitions.AEBlocks;

/** The machines' lamps and moving parts follow the network: on with power, off without. */
final class MachineLampTests {
	private static final BlockPos CELL = new BlockPos(1, 1, 1);

	private MachineLampTests() {
	}

	static void lampsFollowPower(GameTestHelper helper) {
		Map<BlockPos, Block> machines = Map.of(CELL.west(), StockContent.block.get(),
				CELL.east(), CraftingQueueContent.block.get(), CELL.north(), SecurityContent.block.get(),
				CELL.south(), PylonContent.block.get());
		helper.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
		machines.forEach(helper::setBlock);
		helper.startSequence()
				.thenWaitUntil(() -> machines.forEach((pos, block) -> check(helper, powered(helper, pos),
						block + " dark on a powered network")))
				.thenExecute(() -> helper.setBlock(CELL, Blocks.AIR))
				.thenWaitUntil(() -> machines.forEach((pos, block) -> check(helper, !powered(helper, pos),
						block + " lit without power")))
				.thenSucceed();
	}

	private static boolean powered(GameTestHelper helper, BlockPos pos) {
		return helper.getBlockState(pos).getValue(MachineBlock.POWERED);
	}
}
