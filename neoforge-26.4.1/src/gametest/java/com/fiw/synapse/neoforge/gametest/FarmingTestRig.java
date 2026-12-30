package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** A Harvesting Plane on a cable, with a drive and creative power stacked above it. */
final class FarmingTestRig {
	private final GameTestHelper helper;
	final HarvestPlanePart plane;

	FarmingTestRig(GameTestHelper helper, BlockPos cable, Direction side, boolean withCell) {
		this.helper = helper;
		helper.setBlock(cable.above(), AEBlocks.DRIVE.block());
		helper.setBlock(cable.above(2), AEBlocks.CREATIVE_ENERGY_CELL.block());
		if (withCell) {
			helper.getBlockEntity(cable.above(), DriveBlockEntity.class)
					.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		}
		BlockPos absolute = helper.absolutePos(cable);
		PartHelper.setPart(helper.getLevel(), absolute, null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		this.plane = PartHelper.setPart(helper.getLevel(), absolute, side, null, FarmingContent.plane.get());
	}

	void install(Item card, int count) {
		for (int i = 0; i < count; i++) {
			ItemStack rest = plane.getUpgrades().addItems(new ItemStack(card));
			check(rest.isEmpty(), "the plane refused " + card);
		}
	}

	long stored(ItemLike item) {
		var grid = plane.getMainNode().getGrid();
		check(grid != null && plane.isActive(), "the plane is not active");
		return grid.getStorageService().getInventory().getAvailableStacks().get(AEItemKey.of(item));
	}

	/** Wet farmland: dry and bare it turns to dirt at the first random tick, which failed about one run in 25. */
	static BlockState farmland() {
		return Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
	}

	void set(int x, int y, int z, Block block) {
		helper.setBlock(new BlockPos(x, y, z), block);
	}

	void set(int x, int y, int z, BlockState state) {
		helper.setBlock(new BlockPos(x, y, z), state);
	}

	/** A trunk of {@code logs} oak logs from the ground up at 2, 2, with natural leaves around its top. */
	void oak(int logs) {
		for (int y = 2; y < 2 + logs; y++) {
			set(2, y, 2, Blocks.OAK_LOG);
		}
		leavesAround(2, 1 + logs, 2, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
	}

	/** Leaves on the four sides of a log. */
	void leavesAround(int x, int y, int z, BlockState leaves) {
		set(x - 1, y, z, leaves);
		set(x + 1, y, z, leaves);
		set(x, y, z - 1, leaves);
		set(x, y, z + 1, leaves);
	}

	/** Leaves on the four sides and the top of a log. */
	void canopy(int x, int y, int z, BlockState leaves) {
		leavesAround(x, y, z, leaves);
		set(x, y + 1, z, leaves);
	}

	void expect(int x, int y, int z, Block block) {
		BlockState state = helper.getBlockState(new BlockPos(x, y, z));
		check(state.is(block), "at " + x + " " + y + " " + z + " expected " + block + ", found " + state);
	}

	void expect(int x, int y, int z, BlockState expected) {
		BlockState state = helper.getBlockState(new BlockPos(x, y, z));
		check(state == expected, "at " + x + " " + y + " " + z + " expected " + expected + ", found " + state);
	}

	void check(boolean condition, String message) {
		StockKeeperTests.check(helper, condition, message);
	}
}
