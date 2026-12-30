package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.DUST;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.insert;

import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.RedstoneSide;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;

/** What a player sees: dust that joins the Analog Level Emitter and lamps that light. */
final class EmitterRedstoneTests {
	/** Dust laid before the part joins it; a lamp behind the dust and one above a top part light. */
	static void dustAndLamps(GameTestHelper helper) {
		@SuppressWarnings("unchecked")
		var item = (IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get();
		AnalogLevelEmitterPart side = AutomationNetwork.build(helper, item);
		BlockPos behindDust = DUST.north();
		BlockPos aboveCable = CABLE.above();
		helper.setBlock(behindDust, Blocks.REDSTONE_LAMP);
		AnalogLevelEmitterPart top = PartHelper.setPart(helper.getLevel(), helper.absolutePos(CABLE), Direction.UP,
				null, item);
		helper.setBlock(aboveCable, Blocks.REDSTONE_LAMP);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					// Seen from the dust, the cable is to the south.
					check(helper, helper.getBlockState(DUST).getValue(RedstoneWireBlock.SOUTH) != RedstoneSide.NONE,
							"the dust does not join the emitter: " + helper.getBlockState(DUST));
					check(helper, !lit(helper, behindDust) && !lit(helper, aboveCable), "lit with nothing to watch");
					side.getConfig().addFilter(Items.COBBLESTONE);
					top.getConfig().addFilter(Items.COBBLESTONE);
					insert(helper, side, AEItemKey.of(Items.COBBLESTONE), 2000);
				})
				.thenWaitUntil(() -> check(helper, lit(helper, behindDust) && lit(helper, aboveCable),
						"lamps: behind the dust " + lit(helper, behindDust) + ", above " + lit(helper, aboveCable)))
				.thenSucceed();
	}

	private static boolean lit(GameTestHelper helper, BlockPos pos) {
		return helper.getBlockState(pos).getValue(RedstoneLampBlock.LIT);
	}

	private EmitterRedstoneTests() {
	}
}
