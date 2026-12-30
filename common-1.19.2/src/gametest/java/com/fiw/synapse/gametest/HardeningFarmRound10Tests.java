package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.core.definitions.AEItems;
import appeng.me.storage.NetworkStorage;

/** Hardening round 10: Harvesting Plane replant room check and faulty-insert clamping. */
final class HardeningFarmRound10Tests {
	private static final BlockPos CABLE = new BlockPos(2, 3, 2);
	private static final AEItemKey COCOA = AEItemKey.of(Items.COCOA_BEANS);
	private static final AEItemKey PUMPKIN = AEItemKey.of(Items.PUMPKIN);

	/**
	 * Mature cocoa drops 3 beans; with the Replant Module 1 bean goes back on the jungle log so
	 * only 2 need storage room. A network with room for exactly 2 beans must still harvest and
	 * replant instead of stalling, and conserve all 3 beans (2 stored + 1 replanted).
	 */
	static void replantDeductsSeedBeforeRoomCheck(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, false);
		rig.set(2, 2, 1, Blocks.JUNGLE_LOG);
		helper.setBlock(new BlockPos(2, 2, 2), Blocks.COCOA.defaultBlockState()
				.setValue(CocoaBlock.FACING, Direction.NORTH)
				.setValue(CocoaBlock.AGE, CocoaBlock.MAX_AGE));
		long[] stored = { 0 };
		MEStorage roomForTwo = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				if (!COCOA.equals(what)) {
					return 0;
				}
				long room = Math.max(0, 2 - stored[0]);
				long fit = Math.min(amount, room);
				if (mode == Actionable.MODULATE) {
					stored[0] += fit;
				}
				return fit;
			}

			@Override
			public Component getDescription() {
				return Component.literal("room-for-two");
			}
		};

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					((NetworkStorage) rig.plane.getMainNode().getGrid().getStorageService().getInventory())
							.mount(10, roomForTwo);
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.replantModule.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenWaitUntil(() -> {
					var state = helper.getBlockState(new BlockPos(2, 2, 2));
					check(helper, state.is(Blocks.COCOA) && state.getValue(CocoaBlock.AGE) == 0,
							"cocoa not harvested and replanted: " + state);
					check(helper, stored[0] == 2, "expected 2 cocoa stored, got " + stored[0]);
				})
				.thenExecute(() -> {
					int dropped = helper.getEntities(EntityType.ITEM, new BlockPos(2, 2, 2), 3).stream()
							.map(e -> e.getItem()).filter(s -> s.is(Items.COCOA_BEANS))
							.mapToInt(ItemStack::getCount).sum();
					check(helper, dropped == 0, "unexpected cocoa dropped on ground: " + dropped);
				})
				.thenSucceed();
	}

	/**
	 * A faulty storage returning negative on MODULATE insert during Harvesting Plane breakBlock
	 * must never duplicate extra drops onto the ground via Block.popResource.
	 */
	static void faultyInsertNeverDuplicatesHarvestDrops(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, false);
		rig.set(2, 1, 2, FarmingTestRig.farmland());
		rig.set(2, 2, 2, Blocks.PUMPKIN);
		// Only a pumpkin that still hangs on its stem is a crop.
		rig.set(1, 1, 2, FarmingTestRig.farmland());
		rig.set(1, 2, 2, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState()
				.setValue(net.minecraft.world.level.block.AttachedStemBlock.FACING, Direction.EAST));
		MEStorage negInsert = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				if (!PUMPKIN.equals(what)) {
					return 0;
				}
				return mode == Actionable.SIMULATE ? amount : -10;
			}

			@Override
			public Component getDescription() {
				return Component.literal("neg-insert");
			}
		};

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					((NetworkStorage) rig.plane.getMainNode().getGrid().getStorageService().getInventory())
							.mount(10, negInsert);
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(2, 2, 2)).isAir(),
						"pumpkin not broken"))
				.thenExecute(() -> {
					int dropped = helper.getEntities(EntityType.ITEM, new BlockPos(2, 2, 2), 3).stream()
							.map(e -> e.getItem()).filter(s -> s.is(Items.PUMPKIN))
							.mapToInt(ItemStack::getCount).sum();
					check(helper, dropped == 1,
							"negative insert duplicated pumpkin drops: dropped=" + dropped);
				})
				.thenSucceed();
	}

	private HardeningFarmRound10Tests() {
	}
}
