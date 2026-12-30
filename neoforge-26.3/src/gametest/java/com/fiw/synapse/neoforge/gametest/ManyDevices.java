package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.p2p.P2PCollector;
import com.fiw.synapse.terminal.EmitterCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.parts.automation.StorageLevelEmitterPart;

/** A sheet of cables with a level emitter on top and a P2P tunnel under each, for the device lists. */
final class ManyDevices {
	private static final int DEVICES = 20;
	private static final int ROW_BYTES = 800;

	private final StorageLevelEmitterPart first;

	ManyDevices(GameTestHelper helper, BlockPos corner, int width, int depth) {
		var level = helper.getLevel();
		StorageLevelEmitterPart emitter = null;
		for (int x = 0; x < width; x++) {
			for (int z = 0; z < depth; z++) {
				BlockPos pos = helper.absolutePos(corner.offset(x, 0, z));
				PartHelper.setPart(level, pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
				emitter = PartHelper.setPart(level, pos, Direction.UP, null, AEParts.LEVEL_EMITTER.get());
				PartHelper.setPart(level, pos, Direction.DOWN, null, AEParts.REDSTONE_P2P_TUNNEL.get());
			}
		}
		helper.setBlock(corner.offset(width, 0, 0), AEBlocks.CREATIVE_ENERGY_CELL.block());
		first = emitter;
	}

	IGrid grid() {
		return first.getGridNode().getGrid();
	}

	/** Making a list asks each row for its name once, however long the list is. */
	static void listsStayCheap(GameTestHelper helper) {
		ManyDevices devices = new ManyDevices(helper, new BlockPos(0, 2, 0), 5, 4);
		helper.runAfterDelay(40, () -> {
			IGrid grid = devices.grid();
			check(helper, EmitterCollector.collect(grid).size() == DEVICES, "not all emitters are listed");
			check(helper, P2PCollector.collect(grid).size() == DEVICES, "not all tunnels are listed");
			long emitters = PerfMeter.bytes(() -> EmitterCollector.collect(grid)) / DEVICES;
			long tunnels = PerfMeter.bytes(() -> P2PCollector.collect(grid)) / DEVICES;
			check(helper, emitters < ROW_BYTES && tunnels < ROW_BYTES,
					"bytes for each row: " + emitters + " for emitters, " + tunnels + " for tunnels");
			helper.succeed();
		});
	}
}
