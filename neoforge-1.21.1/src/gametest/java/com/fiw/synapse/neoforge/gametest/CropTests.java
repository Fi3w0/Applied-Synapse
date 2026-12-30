package com.fiw.synapse.neoforge.gametest;

import java.util.function.Consumer;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;

/** The Crop Harvester module: mature crops are taken, everything else stays. */
final class CropTests {
	private static final BlockPos CABLE = new BlockPos(2, 3, 2);

	static void harvestsOnlyMatureCrops(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, true);
		BlockState youngWheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3);
		BlockState youngWart = Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 1);
		BlockState loneStem = Blocks.MELON_STEM.defaultBlockState().setValue(StemBlock.AGE, 7);
		BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		BlockState thinSnow = Blocks.SNOW.defaultBlockState();
		// Has an age property at its maximum, but is not a crop.
		BlockState chorus = Blocks.CHORUS_FLOWER.defaultBlockState().setValue(ChorusFlowerBlock.AGE, 5);
		for (int x = 0; x < 5; x++) {
			for (int z = 0; z < 5; z++) {
				rig.set(x, 1, z, Blocks.STONE);
			}
		}
		// Moist: once harvested, bare dry farmland may turn to dirt on a random tick.
		BlockState farmland = FarmingTestRig.farmland();
		rig.set(0, 1, 0, farmland);
		rig.set(1, 1, 0, farmland);
		rig.set(2, 1, 0, farmland);
		rig.set(4, 1, 0, farmland);
		rig.set(4, 1, 2, farmland);
		rig.set(0, 0, 4, Blocks.STONE);
		rig.set(0, 1, 4, Blocks.SAND);
		rig.set(2, 1, 4, Blocks.SOUL_SAND);
		rig.set(3, 1, 4, Blocks.SOUL_SAND);
		rig.set(4, 1, 4, Blocks.GRASS_BLOCK);
		rig.set(2, 1, 2, Blocks.END_STONE);

		// Crops.
		rig.set(0, 2, 0, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
		rig.set(2, 2, 0, ((CropBlock) Blocks.CARROTS).getStateForAge(7));
		rig.set(3, 2, 0, Blocks.MELON);
		rig.set(4, 2, 0, Blocks.ATTACHED_MELON_STEM.defaultBlockState()
				.setValue(AttachedStemBlock.FACING, Direction.WEST));
		// The 1.21.1 test enclosure would break a cactus touching its wall.
		rig.set(-1, 2, 4, Blocks.AIR);
		rig.set(-1, 3, 4, Blocks.AIR);
		rig.set(0, 2, 4, Blocks.CACTUS);
		rig.set(0, 3, 4, Blocks.CACTUS);
		rig.set(2, 2, 4, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
		rig.set(4, 2, 4, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
		rig.set(1, 2, 1, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8));
		// Not crops, or not ready.
		rig.set(1, 2, 0, youngWheat);
		rig.set(0, 2, 2, Blocks.MELON);
		rig.set(1, 2, 2, Blocks.OAK_PLANKS);
		rig.set(2, 2, 2, chorus);
		rig.set(3, 2, 2, leaves);
		rig.set(4, 2, 2, loneStem);
		rig.set(3, 2, 4, youngWart);
		rig.set(3, 2, 1, thinSnow);
		rig.set(1, 2, 3, Blocks.PUMPKIN);
		rig.set(3, 2, 3, Blocks.OAK_LOG);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.expect(0, 2, 0, Blocks.WHEAT);
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 2);
					rig.install(appeng.core.definitions.AEItems.SPEED_CARD.asItem(), 3);
				})
				.thenWaitUntil(() -> {
					rig.expect(0, 2, 0, Blocks.AIR);
					rig.expect(2, 2, 0, Blocks.AIR);
					rig.expect(3, 2, 0, Blocks.AIR);
					rig.expect(0, 3, 4, Blocks.AIR);
					rig.expect(2, 2, 4, Blocks.AIR);
					rig.expect(1, 2, 1, Blocks.AIR);
					rig.expect(4, 2, 4, Blocks.SWEET_BERRY_BUSH.defaultBlockState()
							.setValue(SweetBerryBushBlock.AGE, 1));
				})
				.thenIdle(120)
				.thenExecute(() -> {
					rig.expect(0, 2, 4, Blocks.CACTUS);
					// Still there; young plants may age on a random tick, so only the block is compared.
					rig.expect(1, 2, 0, Blocks.WHEAT);
					rig.expect(0, 2, 2, Blocks.MELON);
					rig.expect(1, 2, 2, Blocks.OAK_PLANKS);
					rig.expect(2, 2, 2, chorus);
					rig.expect(3, 2, 2, leaves);
					rig.expect(4, 2, 2, loneStem);
					rig.expect(3, 2, 4, Blocks.NETHER_WART);
					rig.expect(3, 2, 1, thinSnow);
					rig.expect(1, 2, 3, Blocks.PUMPKIN);
					rig.expect(3, 2, 3, Blocks.OAK_LOG);
					rig.expect(0, 1, 0, Blocks.FARMLAND);
					rig.check(rig.stored(Items.WHEAT) == 1, "wheat " + rig.stored(Items.WHEAT));
					rig.check(rig.stored(Items.CARROT) >= 1, "no carrots");
					rig.check(rig.stored(Items.MELON_SLICE) >= 3, "no melon slices");
					rig.check(rig.stored(Items.CACTUS) == 1, "cactus " + rig.stored(Items.CACTUS));
					rig.check(rig.stored(Items.NETHER_WART) >= 2, "no nether wart");
					rig.check(rig.stored(Items.SWEET_BERRIES) >= 2, "no berries");
				})
				.thenSucceed();
	}

	/** No module, no work. */
	static void doesNothingWithoutAModule(GameTestHelper helper) {
		untouched(helper, true, rig -> rig.install(FarmingContent.rangeCard.get(), 1));
	}

	/** Without a storage cell the drops have nowhere to go, so the crop stays. */
	static void leavesTheCropWhenThereIsNoRoom(GameTestHelper helper) {
		untouched(helper, false, rig -> rig.install(FarmingContent.cropHarvesterModule.get(), 1));
	}

	/** A protection mod cancelling the break event is obeyed. */
	static void obeysProtection(GameTestHelper helper) {
		BlockPos crop = helper.absolutePos(new BlockPos(2, 2, 2));
		Consumer<BreakEvent> protect = event -> {
			if (event.getPos().equals(crop)) {
				event.setCanceled(true);
			}
		};
		NeoForge.EVENT_BUS.addListener(BreakEvent.class, protect);
		untouched(helper, true, rig -> rig.install(FarmingContent.cropHarvesterModule.get(), 1));
	}

	private static void untouched(GameTestHelper helper, boolean withCell, Consumer<FarmingTestRig> upgrade) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, withCell);
		rig.set(2, 1, 2, FarmingTestRig.farmland());
		rig.set(2, 2, 2, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> upgrade.accept(rig))
				.thenIdle(100)
				.thenExecute(() -> {
					rig.check(rig.plane.isActive(), "the plane never ran");
					rig.expect(2, 2, 2, Blocks.WHEAT);
				})
				.thenSucceed();
	}

	private CropTests() {
	}
}
