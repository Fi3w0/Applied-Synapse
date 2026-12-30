package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.core.definitions.AEItems;
import appeng.me.storage.NetworkStorage;

/** Hardening round 53: a compressed form nobody can count, and a tree at the top of the world. */
final class HardeningRound53Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey IRON_BLOCK = AEItemKey.of(Items.IRON_BLOCK);

	/** Bottomless iron blocks of another mod, which names the largest long whatever was asked. */
	private static final class BottomlessBlocks implements MEStorage {
		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (!IRON_BLOCK.equals(what)) {
				return 0;
			}
			return mode == Actionable.SIMULATE ? Long.MAX_VALUE : amount;
		}

		@Override
		public Component getDescription() {
			return Component.literal("bottomless iron blocks");
		}
	}

	/** More blocks than a long can count are plenty to unpack, not none. */
	static void wrappedBlocksStillRefill(GameTestHelper helper) {
		onWrappedBlocks(helper, 0, RuleOptions.NONE.withRefill(true), (keeper, network) -> {
			check(helper, keeper.crafterBusy(), "nothing is unpacked");
		});
	}

	/** What a maximum deletes does not come back, so it waits while the blocks cannot be counted. */
	static void wrappedBlocksDeleteNothing(GameTestHelper helper) {
		onWrappedBlocks(helper, 200, RuleOptions.NONE.withMax(100).withVoidExtra(true), (keeper, network) -> {
			long loose = StockKeeperTests.stored(helper, keeper, IRON);
			long blocks = StockKeeperTests.stored(helper, keeper, IRON_BLOCK);
			// 200 is over the target, so the rule may take nine ingots to compress them.
			check(helper, loose >= 191 && blocks == 5, loose + " of 200 ingots and " + blocks + " of 5 blocks left");
		});
	}

	private interface Outcome {
		void check(StockKeeperBlockEntity keeper, NetworkStorage network);
	}

	private static void onWrappedBlocks(GameTestHelper helper, int ingots, RuleOptions options, Outcome outcome) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		// Without a crafting CPU the keeper's own crafter shows any craft at once.
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					var network = (NetworkStorage) StockKeeperTests.grid(helper, keeper).getStorageService()
							.getInventory();
					network.insert(IRON, ingots, Actionable.MODULATE, IActionSource.empty());
					network.insert(IRON_BLOCK, 5, Actionable.MODULATE, IActionSource.empty());
					MEStorage bottomless = new BottomlessBlocks();
					// AE2 takes from the lowest priority first, so the drive's five are counted before these.
					network.mount(10, bottomless);
					try {
						long counted = network.extract(IRON_BLOCK, Long.MAX_VALUE, Actionable.SIMULATE,
								IActionSource.empty());
						check(helper, counted < 0, "the count did not wrap: " + counted);
						keeper.setRuleItem(0, IRON);
						keeper.setRuleOptions(0, options);
						keeper.runRules();
					} finally {
						network.unmount(bottomless);
						keeper.setRuleItem(0, null);
					}
					outcome.check(keeper, network);
				})
				.thenSucceed();
	}

	/** Above the highest log there is no world, which is not the same as a chunk that is not loaded. */
	static void treeAtTheTopOfTheWorld(GameTestHelper helper) {
		int top = helper.getLevel().getMaxBuildHeight() - 1 - helper.absolutePos(BlockPos.ZERO).getY();
		var rig = new FarmingTestRig(helper, new BlockPos(1, top - 3, 2), Direction.EAST, true);
		for (int y = top - 3; y <= top; y++) {
			rig.set(2, y, 2, Blocks.OAK_LOG);
		}
		rig.leavesAround(2, top, 2, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenWaitUntil(() -> rig.check(rig.stored(Items.OAK_LOG) == 4, "logs " + rig.stored(Items.OAK_LOG)))
				.thenSucceed();
	}

	private HardeningRound53Tests() {
	}
}
