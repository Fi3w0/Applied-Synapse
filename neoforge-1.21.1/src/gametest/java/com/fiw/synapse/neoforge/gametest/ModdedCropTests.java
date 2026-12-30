package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;

/** The Crop Harvester next to Farmer's Delight, whose plants are named by id: it is not compiled against. */
final class ModdedCropTests {
	private static final int WORK = 160;

	/** Rice stands in water and bears on the block above: the plane at the water takes that and leaves the root. */
	static void riceKeepsItsRoot(GameTestHelper helper) {
		FarmingTestRig rig = field(helper, Blocks.DIRT.defaultBlockState());
		for (int x = 1; x < 4; x++) {
			rig.set(x, 2, 0, Blocks.STONE);
			rig.set(x, 2, 4, Blocks.STONE);
			rig.set(4, 2, x, Blocks.STONE);
			for (int z = 1; z < 4; z++) {
				rig.set(x, 2, z, Blocks.WATER);
			}
		}
		rig.set(2, 2, 2, aged("farmersdelight:rice", 3));
		rig.set(2, 3, 2, aged("farmersdelight:rice_panicles", 3));
		// This one has yet to bear.
		rig.set(3, 2, 3, aged("farmersdelight:rice", 3));
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> start(rig, true))
				.thenIdle(WORK)
				.thenExecute(() -> {
					rig.expect(2, 2, 2, block("farmersdelight:rice"));
					rig.expect(3, 2, 3, block("farmersdelight:rice"));
					rig.check(helper.getLevel().getFluidState(helper.absolutePos(new BlockPos(2, 2, 2)))
							.is(Fluids.WATER), "the water is gone");
					long panicles = rig.stored(item("farmersdelight:rice_panicle"));
					rig.check(panicles == 1, "panicles " + panicles);
				})
				.thenSucceed();
	}

	/** Ripe vines are picked, also those further up the rope, and nothing is torn out. */
	static void tomatoesArePicked(GameTestHelper helper) {
		FarmingTestRig rig = field(helper, FarmingTestRig.farmland());
		rig.set(2, 2, 2, aged("farmersdelight:tomatoes", 3));
		rig.set(2, 3, 2, aged("farmersdelight:tomatoes_on_rope", 3));
		rig.set(2, 4, 2, aged("farmersdelight:tomatoes_on_rope", 3));
		rig.set(3, 2, 3, aged("farmersdelight:budding_tomatoes", 4));
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> start(rig, false))
				.thenIdle(WORK)
				.thenExecute(() -> {
					rig.expect(2, 2, 2, block("farmersdelight:tomatoes"));
					rig.expect(2, 3, 2, block("farmersdelight:tomatoes_on_rope"));
					rig.expect(2, 4, 2, block("farmersdelight:tomatoes_on_rope"));
					rig.check(!helper.getBlockState(new BlockPos(3, 2, 3)).isAir(), "the young tomato is gone");
					long tomatoes = rig.stored(item("farmersdelight:tomato"));
					rig.check(tomatoes >= 3, "tomatoes " + tomatoes);
					rig.check(rig.stored(item("farmersdelight:tomato_seeds")) == 0, "a vine was broken");
				})
				.thenSucceed();
	}

	static void cabbagesAndMushroomsAreReplanted(GameTestHelper helper) {
		FarmingTestRig rig = field(helper, FarmingTestRig.farmland());
		rig.set(2, 1, 1, block("farmersdelight:rich_soil"));
		rig.set(2, 2, 1, aged("farmersdelight:brown_mushroom_colony", 3));
		rig.set(2, 2, 2, aged("farmersdelight:cabbages", 7));
		rig.set(2, 2, 3, aged("farmersdelight:onions", 7));
		// Dark enough for a mushroom.
		for (int z = 0; z < 5; z++) {
			for (int x = 1; x < 5; x++) {
				rig.set(x, 4, z, Blocks.STONE);
			}
		}
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> start(rig, true))
				.thenIdle(WORK)
				.thenExecute(() -> {
					rig.expect(2, 2, 2, block("farmersdelight:cabbages"));
					rig.expect(2, 2, 3, block("farmersdelight:onions"));
					BlockState mushroom = helper.getBlockState(new BlockPos(2, 2, 1));
					rig.check(mushroom.is(Blocks.BROWN_MUSHROOM)
							|| mushroom.is(block("farmersdelight:brown_mushroom_colony")), "mushroom " + mushroom);
					rig.check(rig.stored(item("farmersdelight:cabbage")) >= 1, "no cabbage");
					rig.check(rig.stored(item("farmersdelight:onion")) >= 1, "no onion");
					long mushrooms = rig.stored(net.minecraft.world.item.Items.BROWN_MUSHROOM);
					rig.check(mushrooms >= 3, "mushrooms " + mushrooms);
				})
				.thenSucceed();
	}

	/** A plane that looks east over a bed of soil, at the height of the plants. */
	private static FarmingTestRig field(GameTestHelper helper, BlockState soil) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(0, 2, 2), Direction.EAST, true);
		for (int x = 1; x < 5; x++) {
			for (int z = 0; z < 5; z++) {
				rig.set(x, 1, z, soil);
			}
		}
		return rig;
	}

	private static void start(FarmingTestRig rig, boolean replant) {
		rig.install(FarmingContent.rangeCard.get(), 1);
		rig.install(appeng.core.definitions.AEItems.SPEED_CARD.asItem(), 3);
		if (replant) {
			rig.install(FarmingContent.replantModule.get(), 1);
		}
		rig.install(FarmingContent.cropHarvesterModule.get(), 1);
	}

	static BlockState aged(String id, int age) {
		Block block = block(id);
		return block.defaultBlockState().setValue(
				(IntegerProperty) block.getStateDefinition().getProperty("age"), age);
	}

	static Block block(String id) {
		return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id))
				.orElseThrow(() -> new IllegalStateException("no block " + id));
	}

	static Item item(String id) {
		return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id))
				.orElseThrow(() -> new IllegalStateException("no item " + id));
	}

	private ModdedCropTests() {
	}
}
