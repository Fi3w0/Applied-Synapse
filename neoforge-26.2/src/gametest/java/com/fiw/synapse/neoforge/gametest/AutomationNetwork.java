package com.fiw.synapse.neoforge.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneWireBlock;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * A small real network for part tests: creative energy, a drive with a 64k cell, a glass
 * cable at {@link #CABLE} and a part on its north side, with redstone dust in front of it.
 */
final class AutomationNetwork {
	static final BlockPos CABLE = new BlockPos(2, 1, 1);
	static final BlockPos DUST = CABLE.north();
	static final int BOOT_TICKS = 60;

	static <T extends IPart> T build(GameTestHelper helper, IPartItem<T> partItem) {
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		helper.getBlockEntity(new BlockPos(1, 1, 1), DriveBlockEntity.class)
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(DUST.below(), Blocks.STONE);
		helper.setBlock(DUST, Blocks.REDSTONE_WIRE);
		var level = helper.getLevel();
		BlockPos cable = helper.absolutePos(CABLE);
		PartHelper.setPart(level, cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		T part = PartHelper.setPart(level, cable, Direction.NORTH, null, partItem);
		check(helper, part != null, "the part was not placed");
		return part;
	}

	static IGrid grid(GameTestHelper helper, IPart part) {
		var node = part.getGridNode();
		check(helper, node != null && node.getGrid() != null && node.isActive(), "the part is not online");
		return node.getGrid();
	}

	static void insert(GameTestHelper helper, IPart part, AEKey key, long amount) {
		long inserted = grid(helper, part).getStorageService().getInventory()
				.insert(key, amount, Actionable.MODULATE, IActionSource.empty());
		check(helper, inserted == amount, "inserted " + inserted);
	}

	/** Power the dust in front of the part reads. */
	static int dust(GameTestHelper helper) {
		return helper.getBlockState(DUST).getValue(RedStoneWireBlock.POWER);
	}

	static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private AutomationNetwork() {
	}
}
