package com.fiw.synapse.gametest;

import net.minecraft.world.phys.Vec3;
import java.util.List;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.phys.AABB;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Edge cases for Crop Harvester: false gourds, tall columns, tight room and low power. */
final class CropEdgeTests {
	private static final BlockPos CABLE = new BlockPos(2, 3, 2);

	/** An attached stem pointing at a non-gourd block must never cause that block to be broken. */
	static void attachedStemNeverBreaksNonGourd(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, true);
		rig.set(2, 1, 2, Blocks.STONE);
		rig.set(3, 1, 2, FarmingTestRig.farmland());
		rig.set(1, 1, 2, Blocks.STONE);
		rig.set(0, 1, 2, FarmingTestRig.farmland());
		// Place planks / carved pumpkin first, then an attached melon stem facing them without shape update.
		rig.set(2, 2, 2, Blocks.OAK_PLANKS);
		helper.getLevel().setBlock(helper.absolutePos(new BlockPos(3, 2, 2)),
				Blocks.ATTACHED_MELON_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.WEST),
				Block.UPDATE_CLIENTS);
		rig.set(1, 2, 2, Blocks.CARVED_PUMPKIN);
		helper.getLevel().setBlock(helper.absolutePos(new BlockPos(0, 2, 2)),
				Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.EAST),
				Block.UPDATE_CLIENTS);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 2);
					rig.install(AEItems.SPEED_CARD.asItem(), 3);
				})
				.thenIdle(100)
				.thenExecute(() -> {
					rig.check(rig.plane.isActive(), "the plane never ran");
					rig.expect(2, 2, 2, Blocks.OAK_PLANKS);
					rig.expect(1, 2, 2, Blocks.CARVED_PUMPKIN);
					rig.check(rig.stored(Items.OAK_PLANKS) == 0, "planks broken");
					rig.check(rig.stored(Items.CARVED_PUMPKIN) == 0, "carved pumpkin broken");
				})
				.thenSucceed();
	}

	/** A 35-block column must be cut from the true top, never undercut at +32 spilling the rest. */
	static void cutsTallColumnFromTrueTop(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 2), Direction.EAST, true);
		rig.set(2, 1, 2, Blocks.DIRT);
		rig.set(2, 0, 3, Blocks.STONE);
		rig.set(1, 1, 3, Blocks.STONE);
		rig.set(3, 1, 3, Blocks.STONE);
		rig.set(2, 1, 4, Blocks.STONE);
		rig.set(2, 1, 3, Blocks.WATER);
		for (int y = 2; y <= 36; y++) {
			rig.set(2, y, 2, Blocks.SUGAR_CANE);
		}
		BlockPos top = helper.absolutePos(new BlockPos(2, 36, 2));

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.cropHarvesterModule.get(), 1))
				.thenWaitUntil(() -> rig.check(rig.stored(Items.SUGAR_CANE) >= 1, "not harvested"))
				.thenExecute(() -> {
					// After one operation, only the true top (y=36) should be gone; y=2..35 intact, 0 spilled.
					rig.expect(2, 36, 2, Blocks.AIR);
					rig.expect(2, 35, 2, Blocks.SUGAR_CANE);
					rig.expect(2, 34, 2, Blocks.SUGAR_CANE);
					rig.expect(2, 2, 2, Blocks.SUGAR_CANE);
					rig.check(rig.stored(Items.SUGAR_CANE) == 1, "stored " + rig.stored(Items.SUGAR_CANE));
					List<ItemEntity> spilled = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
							new AABB(Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))),
									Vec3.atCenterOf(top.offset(3, 2, 3))));
					rig.check(spilled.isEmpty(), "spilled items: " + spilled.size());
				})
				.thenSucceed();
	}

	/** Sweet berry bush drops up to 3 berries; with room for only 1 it must wait rather than spill. */
	static void waitsWhenSweetBerryDropsExceedRoom(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, false);
		var drive = DriveBlockEntity.class.cast(TestCompat.at(helper, CABLE.above()));
		drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
		rig.set(2, 1, 2, Blocks.GRASS_BLOCK);
		rig.set(2, 2, 2, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					// 1k cell holds 1016 * 8 = 8128 items of a single type; leave room for exactly 1.
					var inv = rig.plane.getMainNode().getGrid().getStorageService().getInventory();
					long filled = inv.insert(AEItemKey.of(Items.SWEET_BERRIES), 8127, Actionable.MODULATE,
							IActionSource.ofMachine(rig.plane));
					rig.check(filled == 8127, "filled " + filled);
					long extra = inv.insert(AEItemKey.of(Items.SWEET_BERRIES), 2, Actionable.SIMULATE,
							IActionSource.ofMachine(rig.plane));
					rig.check(extra == 1, "expected room for 1, got " + extra);
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
				})
				.thenIdle(60)
				.thenExecute(() -> {
					rig.expect(2, 2, 2, Blocks.SWEET_BERRY_BUSH.defaultBlockState()
							.setValue(SweetBerryBushBlock.AGE, 3));
					List<ItemEntity> spilled = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
							new AABB(helper.absolutePos(new BlockPos(2, 2, 2))).inflate(2));
					rig.check(spilled.isEmpty(), "berries spilled: " + spilled.size());
				})
				.thenSucceed();
	}

	/**
	 * A melon costs 8 AE to break plus 1 AE per slice inserted (3..7 slices = 11..15 AE total).
	 * With only 9.5 AE available, the plane must wait instead of breaking without full insert power.
	 */
	static void waitsWhenPowerCoversBreakButNotInsert(GameTestHelper helper) {
		BlockPos cable = CABLE;
		helper.setBlock(cable.above(), AEBlocks.DRIVE.block());
		helper.setBlock(cable.above(2), AEBlocks.ENERGY_CELL.block());
		DriveBlockEntity.class.cast(TestCompat.at(helper, cable.above()))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		EnergyCellBlockEntity cell = EnergyCellBlockEntity.class.cast(TestCompat.at(helper, cable.above(2)));
		TestCompat.charge(helper, cable.above(2), 2000);

		BlockPos absolute = helper.absolutePos(cable);
		PartHelper.setPart(helper.getLevel(), absolute, null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		var plane = PartHelper.setPart(helper.getLevel(), absolute, Direction.DOWN, null, FarmingContent.plane.get());

		helper.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 1, 2), FarmingTestRig.farmland());
		helper.setBlock(new BlockPos(2, 2, 2), Blocks.MELON);
		helper.setBlock(new BlockPos(3, 2, 2), Blocks.ATTACHED_MELON_STEM.defaultBlockState()
				.setValue(AttachedStemBlock.FACING, Direction.WEST));

		boolean[] said = new boolean[1];
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					// Leave 8.5 AE after 1 tick of idle drain: enough for break (8 AE), not enough for
					// break (8 AE) + melon slice insertion (3..7 AE).
					var energy = plane.getMainNode().getGrid().getEnergyService();
					double target = 8.5 + energy.getIdlePowerUsage();
					// AE2 12 counts the power it has only now and then, so all of it goes and the rest comes back.
					energy.extractAEPower(Double.MAX_VALUE, Actionable.MODULATE, appeng.api.config.PowerMultiplier.ONE);
					cell.injectAEPower(target, Actionable.MODULATE);
					plane.getUpgrades().addItems(FarmingContent.cropHarvesterModule.get().getDefaultInstance());
				})
				// Seen while there is some energy left; after that the whole network is off.
				.thenExecuteFor(40, () -> said[0] |= plane.lacksPower() && !plane.lacksRoom())
				.thenExecute(() -> {
					StockKeeperTests.check(helper,
							helper.getBlockState(new BlockPos(2, 2, 2)).is(Blocks.MELON),
							"melon was broken without enough energy for break + insert");
					StockKeeperTests.check(helper, said[0], "the plane did not say that energy is missing");
					// Now supply ample power and verify it cleanly harvests the melon.
					cell.injectAEPower(500.0, Actionable.MODULATE);
				})
				.thenWaitUntil(() -> StockKeeperTests.check(helper,
						helper.getBlockState(new BlockPos(2, 2, 2)).is(Blocks.AIR),
						"melon was not harvested after power returned"))
				.thenExecute(() -> {
					long slices = plane.getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.MELON_SLICE));
					StockKeeperTests.check(helper, slices >= 3 && slices <= 7, "unexpected slices " + slices);
					List<ItemEntity> spilled = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
							new AABB(helper.absolutePos(new BlockPos(2, 2, 2))).inflate(2));
					StockKeeperTests.check(helper, spilled.isEmpty(), "spilled slices: " + spilled.size());
				})
				.thenSucceed();
	}

	private CropEdgeTests() {
	}
}
