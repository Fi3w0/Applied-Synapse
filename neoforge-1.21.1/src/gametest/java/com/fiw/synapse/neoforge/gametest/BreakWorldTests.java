package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.card;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** A plane moved with its saved data, and rings on players who cannot act or eat. */
final class BreakWorldTests {
	private static final int LOGS = 6;

	/** Moved mid-fell with its data (Spatial IO, a schematic): the rest of the old tree is out of reach. */
	static void movedPlaneForgetsItsTree(GameTestHelper helper) {
		BlockPos cable = new BlockPos(1, 2, 2);
		BlockPos moved = cable.south(6);
		FarmingTestRig rig = new FarmingTestRig(helper, cable, Direction.EAST, true);
		rig.set(2, 1, 2, Blocks.DIRT);
		rig.oak(LOGS);
		int[] left = new int[1];
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				.thenWaitUntil(() -> rig.check(logs(helper) <= LOGS - 2, "not two logs yet"))
				.thenExecute(() -> {
					left[0] = logs(helper);
					rig.check(left[0] > 0, "the tree fell before the move");
					move(helper, cable, moved);
				})
				.thenIdle(120)
				.thenExecute(() -> {
					var plane = (com.fiw.synapse.farming.HarvestPlanePart) ((appeng.api.parts.IPartHost) helper
							.getLevel().getBlockEntity(helper.absolutePos(moved))).getPart(Direction.EAST);
					rig.check(plane.isActive(), "the moved plane is not active");
					rig.check(logs(helper) == left[0], "cut the old tree from 6 blocks away, logs left: "
							+ logs(helper) + " of " + left[0]);
				})
				.thenSucceed();
	}

	private static void move(GameTestHelper helper, BlockPos from, BlockPos to) {
		helper.setBlock(to.above(), AEBlocks.DRIVE.block());
		helper.setBlock(to.above(2), AEBlocks.CREATIVE_ENERGY_CELL.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(to.above())).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		var level = helper.getLevel();
		var state = level.getBlockState(helper.absolutePos(from));
		var saved = level.getBlockEntity(helper.absolutePos(from)).saveWithFullMetadata(level.registryAccess());
		level.removeBlockEntity(helper.absolutePos(from));
		helper.setBlock(from, Blocks.AIR);
		helper.setBlock(to, state);
		BlockPos target = helper.absolutePos(to);
		level.removeBlockEntity(target);
		level.setBlockEntity(BlockEntity.loadStatic(target, state, saved, level.registryAccess()));
	}

	private static int logs(GameTestHelper helper) {
		int found = 0;
		for (int y = 2; y < 2 + LOGS; y++) {
			if (helper.getBlockState(new BlockPos(2, y, 2)).is(Blocks.OAK_LOG)) {
				found++;
			}
		}
		return found;
	}

	/** Fruit handed to whoever picks it reaches the network instead of staying with the plane's fake player. */
	static void pickedFruitGivenToThePlayer(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 2), Direction.EAST, true);
		rig.set(2, 2, 2, HandingBush.block.defaultBlockState().setValue(BlockStateProperties.BERRIES, true));
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.cropHarvesterModule.get(), 1))
				.thenWaitUntil(() -> rig.expect(2, 2, 2,
						HandingBush.block.defaultBlockState().setValue(BlockStateProperties.BERRIES, false)))
				.thenIdle(5)
				.thenExecute(() -> rig.check(rig.stored(Items.APPLE) == HandingBush.FRUIT,
						"apples stored: " + rig.stored(Items.APPLE)))
				.thenSucceed();
	}

	/** With keepInventory a dead player still wears the ring; a spectator does too. Neither eats or deposits. */
	static void deadAndSpectatorsDoNothing(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> rig.insert(Items.BREAD, 10))
				.thenIdle(3).thenExecute(() -> {
					Player dead = rig.wearer(rig.ring(card(RingCard.AUTO_FEED), card(RingCard.QUICK_DEPOSIT)));
					dead.setHealth(0);
					idle(helper, rig, dead, "dead player");
					Player ghost = helper.makeMockPlayer(GameType.SPECTATOR);
					ghost.setPos(dead.position());
					RingContent.slot.set(ghost, rig.ring(card(RingCard.AUTO_FEED), card(RingCard.QUICK_DEPOSIT)));
					idle(helper, rig, ghost, "spectator");
				}).thenSucceed();
	}

	private static void idle(GameTestHelper helper, RingRig rig, Player player, String who) {
		player.getFoodData().setFoodLevel(6);
		player.getInventory().setItem(9, new ItemStack(Items.COBBLESTONE, 5));
		RingService.update(player);
		RingActionPayload.of(RingActionPayload.Action.QUICK_DEPOSIT).apply(player);
		check(helper, rig.stored(Items.BREAD) == 10, "fed a " + who);
		check(helper, player.getInventory().getItem(9).getCount() == 5, "deposited for a " + who);
	}

	/** Another mod's item can have food points and no way to eat it: Auto-feed must pass it over. */
	static void skipsFoodNobodyCanEat(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ItemStack odd = new ItemStack(OddItems.uneatable);
		odd.set(DataComponents.FOOD, new FoodProperties(6, 1, false, 1.6F, java.util.Optional.empty(), java.util.List.of()));
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(AEItemKey.of(odd), 4);
			rig.insert(Items.BREAD, 10);
		}).thenIdle(3).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(card(RingCard.AUTO_FEED)));
			player.getFoodData().setFoodLevel(6);
			RingService.update(player);
			check(helper, player.getFoodData().getFoodLevel() == 11, "food " + player.getFoodData().getFoodLevel());
			check(helper, rig.stored(AEItemKey.of(odd)) == 4, "the uneatable food was used up");
		}).thenSucceed();
	}

	private BreakWorldTests() {
	}
}
