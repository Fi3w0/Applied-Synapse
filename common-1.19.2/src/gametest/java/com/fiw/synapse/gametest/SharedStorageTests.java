package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.phys.AABB;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEParts;

/** Two buses on one chest show twice what is there, and nothing may be lost for it. */
final class SharedStorageTests {
	private static final AEItemKey STICK = AEItemKey.of(Items.STICK);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	/** Two buses on one chest count it twice. The maximum must not delete what is really there. */
	static void keeperSeesAChestTwice(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos chest = twoBuses(helper, StockKeeperTests.KEEPER.above(), "minecraft:stick", 0, -1);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> chest(helper, chest).setItem(0,
						new ItemStack(Items.STICK, 64)))
				.thenWaitUntil(() -> check(helper, StockKeeperTests.stored(helper, keeper, STICK) == 128,
						"the chest is not seen twice: " + StockKeeperTests.stored(helper, keeper, STICK)))
				.thenExecute(() -> {
					keeper.setRuleItem(0, STICK);
					keeper.setRuleTarget(0, 0);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(64).withVoidExtra(true));
					for (int pass = 0; pass < 5; pass++) {
						keeper.runRules();
					}
					long left = chest(helper, chest).countItem(Items.STICK)
							+ keeper.store().count(STICK)
							+ inDrive(helper, new BlockPos(1, 1, 1), STICK);
					check(helper, left == 64, left + " of 64 sticks left");
				})
				.thenSucceed();
	}

	/** The same with as much again in a drive, which is emptied first: the count goes down by what was taken. */
	static void keeperSeesPartOfItTwice(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos chest = twoBuses(helper, StockKeeperTests.KEEPER.above(), "minecraft:stick", 5, -1);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					chest(helper, chest).setItem(0, new ItemStack(Items.STICK, 32));
					StorageCells.getCellInventory(
				DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1))).getInternalInventory().getStackInSlot(0), null).insert(STICK, 32, Actionable.MODULATE, IActionSource.empty());
				})
				.thenWaitUntil(() -> check(helper, StockKeeperTests.stored(helper, keeper, STICK) == 96,
						"stored " + StockKeeperTests.stored(helper, keeper, STICK)))
				.thenExecute(() -> {
					keeper.setRuleItem(0, STICK);
					keeper.setRuleTarget(0, 0);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(64).withVoidExtra(true));
					for (int pass = 0; pass < 5; pass++) {
						keeper.runRules();
					}
					long left = chest(helper, chest).countItem(Items.STICK) + keeper.store().count(STICK)
							+ inDrive(helper, new BlockPos(1, 1, 1), STICK);
					check(helper, left == 64, left + " of 64 sticks left");
				})
				.thenSucceed();
	}

	/** Two chests with a bus each are not one: the maximum still works. */
	static void keeperSeesTwoChests(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos above = StockKeeperTests.KEEPER.above();
		cable(helper, above);
		List<BlockPos> chests = List.of(above.east(), above.west());
		for (Direction side : List.of(Direction.EAST, Direction.WEST)) {
			helper.setBlock(above.relative(side), Blocks.CHEST);
			var bus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(above), side, null, BusContent.storageBus.get());
			bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:stick", true)));
		}
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> chests.forEach(at -> chest(helper, at).setItem(0, new ItemStack(Items.STICK, 64))))
				.thenWaitUntil(() -> check(helper, StockKeeperTests.stored(helper, keeper, STICK) == 128, "not both seen"))
				.thenExecute(() -> {
					keeper.setRuleItem(0, STICK);
					keeper.setRuleTarget(0, 0);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(64).withVoidExtra(true));
					keeper.runRules();
					long left = StockKeeperTests.stored(helper, keeper, STICK);
					int real = chests.stream().mapToInt(at -> chest(helper, at).countItem(Items.STICK)).sum();
					check(helper, real == 64, "stored " + left + ", in the chests " + real);
				})
				.thenSucceed();
	}

	/** One cobblestone that two buses show is no two: a job for two must not take it and lose it. */
	static void planCountsAChestTwice(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		// Nothing takes a cobblestone back: no cell, and a limit of 0 on both buses.
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1))).getInternalInventory()
				.setItemDirect(0, ItemStack.EMPTY);
		BlockPos chest = twoBuses(helper, new BlockPos(0, 2, 1), "minecraft:cobblestone", 0, 0);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> chest(helper, chest).setItem(0, new ItemStack(Items.COBBLESTONE, 1)))
				.thenWaitUntil(() -> check(helper, CraftingQueueTests.activeGrid(helper, queue).getStorageService()
						.getInventory().getAvailableStacks().get(COBBLE) == 2, "the chest is not seen twice"))
				.thenExecute(() -> check(helper, queue.enqueue(STONE, 2), "job refused"))
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty(), "the job is still queued"))
				.thenExecute(() -> {
					int real = chest(helper, chest).countItem(Items.COBBLESTONE)
							+ helper.getLevel().getEntitiesOfClass(ItemEntity.class,
									new AABB(helper.absolutePos(new BlockPos(0, 1, 2))).inflate(4)).stream()
									.filter(drop -> drop.getItem().is(Items.COBBLESTONE))
									.mapToInt(drop -> drop.getItem().getCount()).sum();
					check(helper, real == 1, "the cobblestone is gone, or there are " + real);
					check(helper, queue.lastError() && queue.cpus().busy() == 0, "the job was started");
				})
				.thenSucceed();
	}

	/**
	 * A chest east of the cable at {@code above} with a Rule Storage Bus on two of its sides.
	 *
	 * @param limit for a Regulator Card in both, or negative for none
	 */
	static BlockPos twoBuses(GameTestHelper helper, BlockPos above, String item, int priority, int limit) {
		BlockPos chest = above.east();
		helper.setBlock(chest, Blocks.CHEST);
		cable(helper, above);
		cable(helper, above.above());
		cable(helper, chest.above());
		for (Direction side : List.of(Direction.EAST, Direction.DOWN)) {
			var bus = PartHelper.setPart(helper.getLevel(),
					helper.absolutePos(side == Direction.EAST ? above : chest.above()), side, null, BusContent.storageBus.get());
			bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, item, true)));
			if (limit >= 0) {
				bus.getUpgrades().addItems(RegulatorTests.regulator(limit));
			}
			bus.setPriority(priority);
		}
		return chest;
	}

	static BaseContainerBlockEntity chest(GameTestHelper helper, BlockPos at) {
		return BaseContainerBlockEntity.class.cast(TestCompat.at(helper, at));
	}

	static long inDrive(GameTestHelper helper, BlockPos at, AEItemKey key) {
		var cell = StorageCells.getCellInventory(
				DriveBlockEntity.class.cast(TestCompat.at(helper, at)).getInternalInventory().getStackInSlot(0), null);
		return cell == null ? 0 : cell.getAvailableStacks().get(key);
	}

	static void cable(GameTestHelper helper, BlockPos at) {
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(at), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
	}

	private SharedStorageTests() {
	}
}
