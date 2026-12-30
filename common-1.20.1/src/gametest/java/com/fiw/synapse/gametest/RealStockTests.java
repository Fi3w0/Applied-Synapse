package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.grid.RealStock;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.blockentity.misc.ChargerBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** What a network really holds, where more than one bus leads to it, and what may be done with it. */
final class RealStockTests {
	private static final AEItemKey STICK = AEItemKey.of(Items.STICK);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/** More than the maximum in a chest that two buses show: what is too much goes, and no more. */
	static void sharedAboveTheMaximum(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos chest = SharedStorageTests.twoBuses(helper, StockKeeperTests.KEEPER.above(), "minecraft:stick", 0, -1);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					SharedStorageTests.chest(helper, chest).setItem(0, new ItemStack(Items.STICK, 64));
					SharedStorageTests.chest(helper, chest).setItem(1, new ItemStack(Items.STICK, 36));
				})
				.thenWaitUntil(() -> seen(helper, keeper, STICK, 200))
				.thenExecute(() -> {
					trim(keeper, STICK, 64);
					left(helper, SharedStorageTests.chest(helper, chest).countItem(Items.STICK), 64);
				})
				.thenSucceed();
	}

	/** A bus on each half of a double chest: both show all of it. */
	static void bothHalvesOfAChest(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos cable = StockKeeperTests.KEEPER.above();
		List<BlockPos> halves = List.of(cable.east(), cable.east().south());
		var state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST);
		helper.setBlock(halves.get(0), state.setValue(ChestBlock.TYPE, ChestType.RIGHT));
		helper.setBlock(halves.get(1), state.setValue(ChestBlock.TYPE, ChestType.LEFT));
		for (BlockPos half : halves) {
			SharedStorageTests.cable(helper, half.west());
			storageBus(helper, half.west(), Direction.EAST, "minecraft:stick");
		}
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> halves.forEach(half -> SharedStorageTests.chest(helper, half).setItem(0,
						new ItemStack(Items.STICK, 32))))
				.thenWaitUntil(() -> seen(helper, keeper, STICK, 128))
				.thenExecute(() -> {
					trim(keeper, STICK, 64);
					left(helper, halves.stream().mapToInt(half -> SharedStorageTests.chest(helper, half)
							.countItem(Items.STICK)).sum(), 64);
				})
				.thenSucceed();
	}

	/** One bus only, but it faces the interface of a network that counts its chest twice. */
	static void twiceBehindAnInterface(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos cable = StockKeeperTests.KEEPER.above(2);
		SharedStorageTests.cable(helper, cable.below());
		SharedStorageTests.cable(helper, cable);
		storageBus(helper, cable, Direction.EAST, "minecraft:stick");
		BlockPos other = cable.east();
		helper.setBlock(other, AEBlocks.INTERFACE.block());
		helper.setBlock(other.south(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos chest = SharedStorageTests.twoBuses(helper, other.above(), "minecraft:stick", 0, -1);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> SharedStorageTests.chest(helper, chest).setItem(0, new ItemStack(Items.STICK, 64)))
				.thenWaitUntil(() -> seen(helper, keeper, STICK, 128))
				.thenExecute(() -> {
					trim(keeper, STICK, 64);
					left(helper, SharedStorageTests.chest(helper, chest).countItem(Items.STICK), 64);
				})
				.thenSucceed();
	}

	/** Two networks that show each other: everything is there once, on this side and on that. */
	static void networksShowEachOther(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos cable = StockKeeperTests.KEEPER.above(2);
		SharedStorageTests.cable(helper, cable.below());
		SharedStorageTests.cable(helper, cable);
		storageBus(helper, cable, Direction.EAST, "minecraft:stick");
		BlockPos other = cable.east();
		helper.setBlock(other, AEBlocks.INTERFACE.block());
		helper.setBlock(other.south(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		// The way back, over the top: their bus, our interface.
		SharedStorageTests.cable(helper, other.above());
		helper.setBlock(cable.above(), AEBlocks.INTERFACE.block());
		storageBus(helper, other.above(), Direction.WEST, "minecraft:stick");
		BlockPos chest = other.above().east();
		helper.setBlock(chest, Blocks.CHEST);
		storageBus(helper, other.above(), Direction.EAST, "minecraft:stick");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					SharedStorageTests.chest(helper, chest).setItem(0, new ItemStack(Items.STICK, 40));
					StorageCells.getCellInventory(
				DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1))).getInternalInventory().getStackInSlot(0), null).insert(STICK, 30, Actionable.MODULATE, IActionSource.empty());
				})
				.thenWaitUntil(() -> seen(helper, keeper, STICK, 70))
				.thenExecute(() -> {
					var real = new RealStock(StockKeeperTests.grid(helper, keeper), IActionSource.empty());
					left(helper, real.least(STICK, 70, true), 70);
					trim(keeper, STICK, 50);
					left(helper, SharedStorageTests.chest(helper, chest).countItem(Items.STICK)
							+ SharedStorageTests.inDrive(helper, new BlockPos(1, 1, 1), STICK), 50);
				})
				.thenSucceed();
	}

	/** A network seen directly and through another one is there once. */
	static void oneNetworkOnTwoWays(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos cable = StockKeeperTests.KEEPER.above(2);
		BlockPos second = cable.east();
		BlockPos third = second.above().east();
		for (BlockPos at : List.of(second, third)) {
			helper.setBlock(at, AEBlocks.INTERFACE.block());
			helper.setBlock(at.north(), AEBlocks.CREATIVE_ENERGY_CELL.block());
			SharedStorageTests.cable(helper, at.above());
		}
		// Ours goes around the second to the third.
		for (BlockPos at : List.of(cable.below(), cable, cable.south(), cable.south(2), second.south(2),
				second.east().south(2), third.south(2), third.south())) {
			SharedStorageTests.cable(helper, at);
		}
		storageBus(helper, cable, Direction.EAST, "minecraft:stick");
		storageBus(helper, third.south(), Direction.NORTH, "minecraft:stick");
		storageBus(helper, second.above(), Direction.EAST, "minecraft:stick");
		BlockPos chest = third.above().east();
		helper.setBlock(chest, Blocks.CHEST);
		storageBus(helper, third.above(), Direction.EAST, "minecraft:stick");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> SharedStorageTests.chest(helper, chest).setItem(0, new ItemStack(Items.STICK, 64)))
				.thenWaitUntil(() -> seen(helper, keeper, STICK, 128))
				.thenExecute(() -> {
					trim(keeper, STICK, 64);
					left(helper, SharedStorageTests.chest(helper, chest).countItem(Items.STICK), 64);
				})
				.thenSucceed();
	}

	/** 64 ingots shown twice are not above a target of 48 and its margin. */
	static void packsNothingThatIsNotThere(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos chest = SharedStorageTests.twoBuses(helper, StockKeeperTests.KEEPER.above(), "minecraft:iron_ingot", 0, -1);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> SharedStorageTests.chest(helper, chest).setItem(0, new ItemStack(Items.IRON_INGOT, 64)))
				.thenWaitUntil(() -> seen(helper, keeper, IRON, 128))
				.thenExecute(() -> {
					keeper.setRuleItem(0, IRON);
					keeper.setRuleTarget(0, 48);
				})
				.thenExecuteFor(60, () -> keeper.runRules())
				.thenExecute(() -> left(helper, SharedStorageTests.chest(helper, chest).countItem(Items.IRON_INGOT), 64))
				.thenSucceed();
	}

	/** A Charger gives a charged crystal and takes none back, and a Void Card says it did. Looking must change nothing. */
	static void lookingTakesNothing(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		AEItemKey crystal = AEItemKey.of(AEItems.CERTUS_QUARTZ_CRYSTAL_CHARGED.asItem());
		BlockPos above = StockKeeperTests.KEEPER.above();
		BlockPos charger = above.east();
		helper.setBlock(charger, AEBlocks.CHARGER.block());
		SharedStorageTests.cable(helper, above);
		SharedStorageTests.cable(helper, above.above());
		SharedStorageTests.cable(helper, charger.above());
		for (Direction side : List.of(Direction.EAST, Direction.DOWN)) {
			var bus = PartHelper.setPart(helper.getLevel(),
					helper.absolutePos(side == Direction.EAST ? above : charger.above()), side, null,
					AEParts.STORAGE_BUS.asItem());
			bus.getUpgrades().addItems(AEItems.VOID_CARD.stack());
		}
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> ChargerBlockEntity.class.cast(TestCompat.at(helper, charger)).getInternalInventory()
						.setItemDirect(0, crystal.toStack()))
				.thenWaitUntil(() -> seen(helper, keeper, crystal, 2))
				.thenExecute(() -> {
					trim(keeper, crystal, 1);
					left(helper, ChargerBlockEntity.class.cast(TestCompat.at(helper, charger)).getInternalInventory()
							.getStackInSlot(0).getCount(), 1);
				})
				.thenSucceed();
	}

	/** A cauldron takes whole buckets. Half of one is not taken out for it, since nothing takes it back. */
	static void halfABucketStays(GameTestHelper helper) {
		AEFluidKey water = AEFluidKey.of(Fluids.WATER);
		long bucket = AEFluidKey.AMOUNT_BUCKET;
		long[] left = { bucket / 2 };
		MEStorage half = new MEStorage() {
			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
				long taken = Math.min(left[0], amount);
				left[0] -= mode == Actionable.MODULATE ? taken : 0;
				return taken;
			}

			@Override
			public Component getDescription() {
				return Component.empty();
			}
		};
		MEStorage cauldron = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
				return amount >= bucket ? bucket : 0;
			}

			@Override
			public Component getDescription() {
				return Component.empty();
			}
		};
		long moved = RuleExportBusPart.push(half, half, cauldron, (amount, mode, multiplier) -> amount, water, bucket,
				IActionSource.empty(), (key, amount) -> check(helper, false, amount + " held back"));
		check(helper, moved == 0 && left[0] == bucket / 2, "moved " + moved + ", left " + left[0]);
		helper.succeed();
	}

	private static void storageBus(GameTestHelper helper, BlockPos cable, Direction side, String item) {
		var bus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cable), side, null, BusContent.storageBus.get());
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, item, true)));
	}

	private static void trim(StockKeeperBlockEntity keeper, AEItemKey key, int max) {
		keeper.setRuleItem(0, key);
		keeper.setRuleTarget(0, 0);
		keeper.setRuleOptions(0, RuleOptions.NONE.withMax(max).withVoidExtra(true));
		for (int pass = 0; pass < 5; pass++) {
			keeper.runRules();
		}
	}

	private static void seen(GameTestHelper helper, StockKeeperBlockEntity keeper, AEItemKey key, long amount) {
		long stored = StockKeeperTests.stored(helper, keeper, key);
		check(helper, stored == amount, "the network shows " + stored);
	}

	private static void left(GameTestHelper helper, long left, long wanted) {
		check(helper, left == wanted, left + " left, not " + wanted);
	}

	private RealStockTests() {
	}
}
