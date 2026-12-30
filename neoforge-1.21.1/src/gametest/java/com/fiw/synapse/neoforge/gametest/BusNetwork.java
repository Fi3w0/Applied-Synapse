package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;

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
import appeng.parts.AEBasePart;

/**
 * A small real network for bus tests: creative energy, a drive with a 64k cell, and a cable
 * at {@link #BUS} carrying the bus under test, which faces a chest to the east.
 */
final class BusNetwork {
	static final BlockPos BUS = new BlockPos(2, 1, 1);
	static final BlockPos CHEST = new BlockPos(3, 1, 1);
	static final int BOOT_TICKS = 40;

	private BusNetwork() {
	}

	static <T extends IPart> T build(GameTestHelper helper, IPartItem<T> busItem) {
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(CHEST, Blocks.CHEST);
		BlockPos bus = helper.absolutePos(BUS);
		PartHelper.setPart(helper.getLevel(), bus, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		T part = PartHelper.setPart(helper.getLevel(), bus, Direction.EAST, null, busItem);
		check(helper, part != null, "the bus was not placed");
		return part;
	}

	static ItemStack filterCard(boolean invert, Rule... rules) {
		ItemStack card = new ItemStack(FilterContent.item.get());
		RuleFilterItem.setFilter(card, new RuleFilter(List.of(rules), invert));
		return card;
	}

	static IGrid grid(GameTestHelper helper, IPart part) {
		IGrid grid = ((AEBasePart) part).getMainNode().getGrid();
		check(helper, grid != null && ((AEBasePart) part).getMainNode().isActive(), "the bus is not active");
		return grid;
	}

	static void insert(GameTestHelper helper, IPart part, AEKey key, long amount) {
		long done = grid(helper, part).getStorageService().getInventory().insert(key, amount, Actionable.MODULATE,
				IActionSource.empty());
		check(helper, done == amount, "inserted " + done + " of " + key);
	}

	static long stored(GameTestHelper helper, IPart part, AEKey key) {
		return grid(helper, part).getStorageService().getInventory().getAvailableStacks().get(key);
	}

	static Container chest(GameTestHelper helper) {
		return BaseContainerBlockEntity.class.cast(helper.getBlockEntity(CHEST));
	}

	static int inChest(GameTestHelper helper, Item item) {
		return chest(helper).countItem(item);
	}
}
