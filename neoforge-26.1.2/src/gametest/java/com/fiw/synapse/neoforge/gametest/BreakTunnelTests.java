package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.core.p2p.P2PFrequency;
import com.fiw.synapse.grid.GridLookup;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.p2p.P2PCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;

import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.parts.p2p.P2PTunnelPart;

/** P2P tunnels of two types and one frequency. */
final class BreakTunnelTests {
	/** AE2 has one input per frequency, whatever its type: an item tunnel must not cut a redstone link. */
	static void inputOfAnotherType(GameTestHelper helper) {
		var level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cable = helper.absolutePos(new BlockPos(1, 1, 1));
		PartHelper.setPart(level, cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		P2PTunnelPart<?> input = PartHelper.setPart(level, cable, Direction.NORTH, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());
		P2PTunnelPart<?> output = PartHelper.setPart(level, cable, Direction.SOUTH, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());
		P2PTunnelPart<?> items = PartHelper.setPart(level, cable, Direction.UP, null,
				AEParts.ITEM_P2P_TUNNEL.asItem());
		short freq = (short) 0x1A2B;
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					var grid = GridLookup.find(level, cable);
					var server = level.getServer();
					check(helper, P2PCollector.moveInput(grid, server, PartTarget.of(input), freq), "no redstone input");
					check(helper, P2PCollector.setOutputFrequency(grid, server, PartTarget.of(output), freq),
							"no redstone output");
					boolean moved = P2PCollector.moveInput(grid, server, PartTarget.of(items), freq);
					check(helper, output.getInput() == input, "the item tunnel cut the redstone link");
					check(helper, !input.isOutput() && input.getFrequency() == freq, "the redstone input changed");
					check(helper, !moved && items.getFrequency() == P2PFrequency.UNBOUND, "the item tunnel took " + freq);
					check(helper, P2PCollector.moveInput(grid, server, PartTarget.of(items), P2PFrequency.UNBOUND),
							"no new frequency for the item tunnel");
					check(helper, items.getFrequency() != freq && !items.isOutput(), "wrong new input");
				})
				.thenSucceed();
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		StockKeeperTests.check(helper, condition, message);
	}

	private BreakTunnelTests() {
	}
}
