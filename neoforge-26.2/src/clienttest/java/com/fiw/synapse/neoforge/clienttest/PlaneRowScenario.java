package com.fiw.synapse.neoforge.clienttest;

import java.util.Set;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;

import appeng.api.parts.IPartHost;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/**
 * Three Harvesting Planes side by side on powered cables, seen from the front: the screenshot
 * shows whether they join into one face like AE2's planes.
 */
final class PlaneRowScenario implements ClientScenario {
	private static final BlockPos FIRST = new BlockPos(0, 101, 0);

	@Override
	public String name() {
		return "harvesting_plane_row";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(PlaneRowScenario::build);
		test.waitServer("three joined planes", server -> {
			var middle = plane(server, 1);
			return middle != null && middle.getConnections().isLeft() && middle.getConnections().isRight();
		});
		test.waitTicks(40);
		test.input.move(1, 1);
		test.screenshot("front");
	}

	private static void build(MinecraftServer server) {
		var level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(FIRST.offset(-3, -2, -2), FIRST.offset(5, -2, 5))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(FIRST.west(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		for (int i = 0; i < 3; i++) {
			BlockPos pos = FIRST.east(i);
			PartHelper.setPart(level, pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			PartHelper.setPart(level, pos, Direction.SOUTH, null, FarmingContent.plane.get());
		}
		// Standing three blocks south of the middle plane, eyes level with it.
		PartRig.player(server).teleportTo(level, FIRST.getX() + 1.5, FIRST.getY() - 1, FIRST.getZ() + 3.5, Set.of(),
				180.0F, 10.0F, true);
	}

	private static HarvestPlanePart plane(MinecraftServer server, int index) {
		if (server.overworld().getBlockEntity(FIRST.east(index)) instanceof IPartHost host
				&& host.getPart(Direction.SOUTH) instanceof HarvestPlanePart plane) {
			return plane;
		}
		return null;
	}
}
