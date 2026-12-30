package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.ring.AimPayload;
import com.fiw.synapse.ring.AimPayload.Kind;
import com.fiw.synapse.ring.AimReader;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/** Game tests of what the server tells a ring wearer about the block under the crosshair. */
final class RingAimTests {
	private RingAimTests() {
	}

	/** A drive with power, a device without, a plain block, and nine devices on eight channels. */
	static void devices(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos dark = new BlockPos(6, 1, 1);
		BlockPos stone = new BlockPos(4, 1, 6);
		BlockPos cell = new BlockPos(1, 1, 5);
		helper.setBlock(dark, AEBlocks.INTERFACE.block());
		helper.setBlock(stone, Blocks.STONE);
		helper.setBlock(cell, AEBlocks.CREATIVE_ENERGY_CELL.block());
		for (int i = 0; i < 9; i++) {
			helper.setBlock(new BlockPos(1 + i % 3, 1, 6 + i / 3), AEBlocks.INTERFACE.block());
		}
		BlockPos cable = new BlockPos(6, 1, 4);
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cable), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			expect(helper, RingRig.DRIVE, rig.grid(), Kind.ONLINE);
			expect(helper, RingRig.DRIVE, null, Kind.ONLINE);
			expect(helper, dark, null, Kind.NO_POWER);
			expect(helper, cable, null, Kind.NO_POWER);
			expect(helper, stone, rig.grid(), Kind.NOTHING);
			expect(helper, new BlockPos(1, 1, 6), null, Kind.NO_CHANNEL);
		}).thenSucceed();
	}

	/** A crop in front of a plane counts from its first day, but only with the module and the ring's own network. */
	static void crops(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(2, 2, 2), Direction.EAST, true);
		BlockPos crop = new BlockPos(3, 2, 2);
		helper.setBlock(crop.below(), FarmingTestRig.farmland());
		helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 2));
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			IGrid grid = rig.plane.getMainNode().getGrid();
			expect(helper, crop, grid, Kind.NOTHING);
			rig.install(FarmingContent.cropHarvesterModule.get(), 1);
			expect(helper, crop, grid, Kind.HARVEST);
			expect(helper, crop, null, Kind.NOTHING);
			// The wheat stands between the player and its field.
			helper.setBlock(crop, Blocks.AIR);
			expect(helper, crop.below(), grid, Kind.NOTHING);
		}).thenSucceed();
	}

	/** What a player just above the block and looking down at it is told. */
	static void expect(GameTestHelper helper, BlockPos relative, @Nullable IGrid grid, Kind kind) {
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos pos = helper.absolutePos(relative);
		player.setPos(pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.3);
		player.lookAt(EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(pos));
		player.setYHeadRot(player.getYRot());
		AimPayload aim = AimReader.read(player, grid);
		check(helper, aim.kind() == kind, "at " + relative + " expected " + kind + ", got " + aim.kind());
		check(helper, kind == Kind.NOTHING || aim.pos().equals(pos), "told about " + aim.pos() + ", not " + pos);
	}
}
