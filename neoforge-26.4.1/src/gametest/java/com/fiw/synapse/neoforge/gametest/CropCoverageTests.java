package com.fiw.synapse.neoforge.gametest;

import java.util.List;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.TorchflowerCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

import appeng.core.definitions.AEItems;

/** Coverage for remaining vanilla crops, non-crops/decorations, and sideways planes with Range Card. */
final class CropCoverageTests {
	private static final BlockPos CABLE = new BlockPos(3, 3, 3);

	/** Kelp, sugar cane, bamboo, pitcher crop, torchflower on farmland, cocoa and cave vines. */
	static void harvestsAllRemainingVanillaCrops(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, true);
		BlockState farmland = FarmingTestRig.farmland();
		for (int x = 1; x <= 5; x++) {
			for (int z = 1; z <= 5; z++) {
				rig.set(x, 1, z, Blocks.DIRT);
			}
		}
		// Kelp column in a 1x1x3 stone tank at (1, 2..3, 1).
		for (int y = 2; y <= 3; y++) {
			rig.set(0, y, 1, Blocks.STONE);
			rig.set(2, y, 1, Blocks.STONE);
			rig.set(1, y, 0, Blocks.STONE);
			rig.set(1, y, 2, Blocks.STONE);
		}
		rig.set(1, 2, 1, Blocks.KELP_PLANT);
		rig.set(1, 3, 1, Blocks.KELP);

		// Sugar cane column at (3, 2..3, 1) with contained water at (4, 1, 1).
		rig.set(4, 0, 1, Blocks.STONE);
		rig.set(5, 1, 1, Blocks.STONE);
		rig.set(4, 1, 0, Blocks.STONE);
		rig.set(4, 1, 2, Blocks.STONE);
		rig.set(4, 1, 1, Blocks.WATER);
		rig.set(3, 2, 1, Blocks.SUGAR_CANE);
		rig.set(3, 3, 1, Blocks.SUGAR_CANE);

		// Bamboo column at (5, 2..3, 3).
		rig.set(5, 2, 3, Blocks.BAMBOO);
		rig.set(5, 3, 3, Blocks.BAMBOO);

		// Mature pitcher crop (age 4, lower+upper) at (1, 2..3, 3) and immature (age 0) at (1, 2, 4).
		rig.set(1, 1, 3, farmland);
		rig.set(1, 2, 3, Blocks.PITCHER_CROP.defaultBlockState()
				.setValue(PitcherCropBlock.AGE, 4).setValue(PitcherCropBlock.HALF, DoubleBlockHalf.LOWER));
		rig.set(1, 3, 3, Blocks.PITCHER_CROP.defaultBlockState()
				.setValue(PitcherCropBlock.AGE, 4).setValue(PitcherCropBlock.HALF, DoubleBlockHalf.UPPER));
		rig.set(1, 1, 4, farmland);
		BlockState youngPitcher = Blocks.PITCHER_CROP.defaultBlockState()
				.setValue(PitcherCropBlock.AGE, 0).setValue(PitcherCropBlock.HALF, DoubleBlockHalf.LOWER);
		rig.set(1, 2, 4, youngPitcher);

		// Torchflower on farmland at (2, 2, 5) vs decorative torchflower on grass at (3, 2, 5).
		rig.set(2, 1, 5, farmland);
		rig.set(2, 2, 5, Blocks.TORCHFLOWER);
		rig.set(3, 1, 5, Blocks.GRASS_BLOCK);
		rig.set(3, 2, 5, Blocks.TORCHFLOWER);

		// Cocoa (mature age 2 and immature age 0) on jungle log at (5, 2, 5).
		rig.set(5, 2, 5, Blocks.JUNGLE_LOG);
		rig.set(4, 2, 5, Blocks.COCOA.defaultBlockState()
				.setValue(CocoaBlock.FACING, Direction.EAST).setValue(CocoaBlock.AGE, 2));
		BlockState youngCocoa = Blocks.COCOA.defaultBlockState()
				.setValue(CocoaBlock.FACING, Direction.SOUTH).setValue(CocoaBlock.AGE, 0);
		rig.set(5, 2, 4, youngCocoa);

		// Cave vines with berries=true at (1, 2, 5) and berries=false at (2, 2, 3).
		rig.set(1, 3, 5, Blocks.STONE);
		rig.set(1, 2, 5, Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVines.BERRIES, true));
		rig.set(2, 3, 3, Blocks.STONE);
		BlockState dryVine = Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVines.BERRIES, false);
		rig.set(2, 2, 3, dryVine);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 2);
					rig.install(AEItems.SPEED_CARD.asItem(), 3);
				})
				.thenWaitUntil(() -> {
					rig.expect(1, 3, 1, Blocks.WATER);
					rig.expect(3, 3, 1, Blocks.AIR);
					rig.expect(5, 3, 3, Blocks.AIR);
					rig.expect(1, 2, 3, Blocks.AIR);
					rig.expect(2, 2, 5, Blocks.AIR);
					rig.expect(4, 2, 5, Blocks.AIR);
					rig.expect(1, 2, 5, Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVines.BERRIES, false));
				})
				.thenIdle(80)
				.thenExecute(() -> {
					// Bases and immature/decorative blocks stay untouched.
					rig.check(helper.getBlockState(new BlockPos(1, 2, 1)).is(Blocks.KELP)
							|| helper.getBlockState(new BlockPos(1, 2, 1)).is(Blocks.KELP_PLANT),
							"kelp base lost");
					rig.expect(3, 2, 1, Blocks.SUGAR_CANE);
					rig.expect(5, 2, 3, Blocks.BAMBOO);
					rig.expect(1, 3, 3, Blocks.AIR);
					rig.expect(1, 2, 4, Blocks.PITCHER_CROP);
					rig.expect(3, 2, 5, Blocks.TORCHFLOWER);
					rig.expect(5, 2, 5, Blocks.JUNGLE_LOG);
					rig.expect(5, 2, 4, Blocks.COCOA);
					rig.expect(2, 2, 3, dryVine);

					rig.check(rig.stored(Items.KELP) >= 1, "kelp " + rig.stored(Items.KELP));
					rig.check(rig.stored(Items.SUGAR_CANE) >= 1, "sugar cane " + rig.stored(Items.SUGAR_CANE));
					rig.check(rig.stored(Items.BAMBOO) >= 1, "bamboo " + rig.stored(Items.BAMBOO));
					rig.check(rig.stored(Items.PITCHER_PLANT) == 1, "pitcher " + rig.stored(Items.PITCHER_PLANT));
					rig.check(rig.stored(Items.TORCHFLOWER) == 1, "torchflower " + rig.stored(Items.TORCHFLOWER));
					rig.check(rig.stored(Items.COCOA_BEANS) == 3, "cocoa " + rig.stored(Items.COCOA_BEANS));
					rig.check(rig.stored(Items.GLOW_BERRIES) == 1, "glow berries " + rig.stored(Items.GLOW_BERRIES));
					List<ItemEntity> spilled = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
							new AABB(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))),
									net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(6, 5, 6)))));
					rig.check(spilled.isEmpty(), "spilled drops: " + spilled.size());
				})
				.thenSucceed();
	}

	/** With both modules active, non-crop plants, saplings, double flowers and player blocks stay intact. */
	static void neverBreaksVanillaNonCropsAndDecorations(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, true);
		BlockState farmland = FarmingTestRig.farmland();
		for (int x = 1; x <= 5; x++) {
			for (int z = 1; z <= 5; z++) {
				rig.set(x, 1, z, Blocks.GRASS_BLOCK);
			}
		}
		rig.set(1, 1, 1, farmland);
		rig.set(2, 1, 1, farmland);
		rig.set(3, 1, 1, farmland);
		rig.set(4, 1, 1, farmland);

		BlockState torchCrop0 = Blocks.TORCHFLOWER_CROP.defaultBlockState().setValue(TorchflowerCropBlock.AGE, 0);
		BlockState torchCrop1 = Blocks.TORCHFLOWER_CROP.defaultBlockState().setValue(TorchflowerCropBlock.AGE, 1);
		BlockState youngPitcher = Blocks.PITCHER_CROP.defaultBlockState()
				.setValue(PitcherCropBlock.AGE, 0).setValue(PitcherCropBlock.HALF, DoubleBlockHalf.LOWER);
		BlockState propagule = Blocks.MANGROVE_PROPAGULE.defaultBlockState()
				.setValue(MangrovePropaguleBlock.AGE, 4);

		rig.set(1, 2, 1, torchCrop0);
		rig.set(2, 2, 1, torchCrop1);
		rig.set(2, 3, 1, Blocks.STONE);
		rig.set(3, 2, 1, youngPitcher);
		rig.set(4, 2, 1, Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 1));
		rig.set(5, 2, 1, propagule);
		rig.set(5, 3, 1, Blocks.STONE);
		rig.set(1, 2, 2, Blocks.OAK_SAPLING);
		rig.set(1, 3, 2, Blocks.STONE);
		rig.set(2, 2, 2, Blocks.BAMBOO_SAPLING);
		rig.set(2, 3, 2, Blocks.STONE);
		rig.set(3, 2, 2, Blocks.AZALEA);
		rig.set(4, 2, 2, Blocks.FLOWERING_AZALEA);
		rig.set(5, 2, 2, Blocks.PITCHER_PLANT.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
		rig.set(5, 3, 2, Blocks.PITCHER_PLANT.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
		rig.set(1, 2, 3, Blocks.ROSE_BUSH.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
		rig.set(1, 3, 3, Blocks.ROSE_BUSH.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
		rig.set(2, 2, 3, Blocks.TORCHFLOWER);
		rig.set(3, 2, 3, Blocks.CHEST);
		rig.set(4, 2, 3, Blocks.DIAMOND_BLOCK);
		rig.set(5, 2, 3, Blocks.SHROOMLIGHT);
		rig.set(1, 2, 4, Blocks.MOSS_BLOCK);
		rig.set(2, 2, 4, Blocks.CRIMSON_FUNGUS);
		rig.set(3, 2, 4, Blocks.WARPED_FUNGUS);
		rig.set(4, 1, 4, Blocks.PODZOL);
		rig.set(4, 2, 4, Blocks.RED_MUSHROOM);
		rig.set(5, 2, 4, Blocks.BEDROCK);
		rig.set(1, 2, 5, Blocks.BAMBOO);
		rig.set(1, 3, 5, Blocks.STONE);
		rig.set(3, 0, 5, Blocks.STONE);
		rig.set(3, 1, 5, Blocks.SAND);
		rig.set(3, 2, 5, Blocks.CACTUS);
		rig.set(3, 3, 5, Blocks.STONE);
		rig.set(5, 2, 5, Blocks.CARVED_PUMPKIN);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 2);
					rig.install(AEItems.SPEED_CARD.asItem(), 2);
				})
				.thenIdle(120)
				.thenExecute(() -> {
					rig.check(rig.plane.isActive(), "the plane never ran");
					rig.expect(1, 2, 1, Blocks.TORCHFLOWER_CROP);
					rig.expect(2, 2, 1, Blocks.TORCHFLOWER_CROP);
					rig.expect(3, 2, 1, Blocks.PITCHER_CROP);
					rig.expect(4, 2, 1, Blocks.CARROTS);
					rig.expect(5, 2, 1, Blocks.MANGROVE_PROPAGULE);
					rig.expect(1, 2, 2, Blocks.OAK_SAPLING);
					rig.expect(2, 2, 2, Blocks.BAMBOO_SAPLING);
					rig.expect(3, 2, 2, Blocks.AZALEA);
					rig.expect(4, 2, 2, Blocks.FLOWERING_AZALEA);
					rig.expect(5, 2, 2, Blocks.PITCHER_PLANT);
					rig.expect(1, 2, 3, Blocks.ROSE_BUSH);
					rig.expect(2, 2, 3, Blocks.TORCHFLOWER);
					rig.expect(3, 2, 3, Blocks.CHEST);
					rig.expect(4, 2, 3, Blocks.DIAMOND_BLOCK);
					rig.expect(5, 2, 3, Blocks.SHROOMLIGHT);
					rig.expect(1, 2, 4, Blocks.MOSS_BLOCK);
					rig.expect(2, 2, 4, Blocks.CRIMSON_FUNGUS);
					rig.expect(3, 2, 4, Blocks.WARPED_FUNGUS);
					rig.expect(4, 2, 4, Blocks.RED_MUSHROOM);
					rig.expect(5, 2, 4, Blocks.BEDROCK);
					rig.expect(1, 2, 5, Blocks.BAMBOO);
					rig.expect(3, 2, 5, Blocks.CACTUS);
					rig.expect(5, 2, 5, Blocks.CARVED_PUMPKIN);
					rig.check(rig.plane.getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().isEmpty(), "non-crop items were stored");
				})
				.thenSucceed();
	}

	/** A sideways plane with a Range Card harvests its forward 3x3 only, never behind or outside it. */
	static void sidewaysPlaneWithRangeCardStaysInBounds(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(3, 2, 4), Direction.NORTH, true);
		BlockState farmland = FarmingTestRig.farmland();
		BlockState mature = ((CropBlock) Blocks.WHEAT).getStateForAge(7);
		// Facing NORTH from (3, 2, 4), front is (3, 2, 3); radius 1 covers x=2..4, z=1..3.
		for (int x = 1; x <= 5; x++) {
			for (int z = 0; z <= 5; z++) {
				if (x == 3 && z == 4) {
					continue;
				}
				rig.set(x, 1, z, farmland);
			}
		}
		// Inside forward 3x3 corners.
		rig.set(2, 2, 1, mature);
		rig.set(4, 2, 3, mature);
		// Outside: behind plane (z=5), too far north (z=0), and outside sides (x=1, x=5).
		rig.set(3, 2, 5, mature);
		rig.set(3, 2, 0, mature);
		rig.set(1, 2, 2, mature);
		rig.set(5, 2, 2, mature);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenWaitUntil(() -> {
					rig.expect(2, 2, 1, Blocks.AIR);
					rig.expect(4, 2, 3, Blocks.AIR);
				})
				.thenIdle(80)
				.thenExecute(() -> {
					rig.expect(3, 2, 5, Blocks.WHEAT);
					rig.expect(3, 2, 0, Blocks.WHEAT);
					rig.expect(1, 2, 2, Blocks.WHEAT);
					rig.expect(5, 2, 2, Blocks.WHEAT);
					rig.check(rig.stored(Items.WHEAT) == 2, "wheat " + rig.stored(Items.WHEAT));
				})
				.thenSucceed();
	}

	private CropCoverageTests() {
	}
}
