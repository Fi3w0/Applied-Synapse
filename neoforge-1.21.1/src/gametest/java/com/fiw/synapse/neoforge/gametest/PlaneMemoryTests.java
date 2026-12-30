package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;
import java.util.UUID;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.milestone.Milestone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEItemKey;

/** What a Harvesting Plane remembers of its trees, and whose drops it leaves alone. */
final class PlaneMemoryTests {
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final BlockPos CABLE = new BlockPos(1, 2, 2);

	/** A plane copied to the same place of another dimension is not at its tree any more. */
	static void copiedToAnotherDimension(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		rig.oak(6);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				.thenWaitUntil(() -> rig.expect(2, 7, 2, Blocks.AIR))
				.thenExecute(() -> {
					BlockPos left = helper.absolutePos(new BlockPos(2, 3, 2));
					var settings = FarmingContent.settings.get();
					ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
					check(helper, copy(helper, helper.getLevel()).tends(helper.getLevel(), left, settings),
							"the tree is forgotten where it stands");
					check(helper, !copy(helper, nether).tends(nether, left, settings), "the plane goes on in the Nether");
				})
				.thenSucceed();
	}

	/** What is left of a tree in a chunk that is not loaded is still known after another tree was felled. */
	static void remembersTheUnloadedTree(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockPos far = helper.absolutePos(CABLE).offset(100_000, 0, 0);
		HarvestPlanePart[] plane = new HarvestPlanePart[1];
		ServerPlayer player = TestConnections.join(helper, "Lumberjack", packet -> {
		});
		rig.plane.getMainNode().setOwningPlayer(player);
		rig.oak(4);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var level = helper.getLevel();
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					BlockPos pos = helper.absolutePos(CABLE);
					BlockEntity old = level.getBlockEntity(pos);
					var saved = old.saveWithFullMetadata(level.registryAccess());
					var data = saved.getCompound("east");
					data.put("tree", BlockPos.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.of(far)).result().orElseThrow());
					data.put("tree_from", BlockPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).result().orElseThrow());
					data.putString("tree_log", "minecraft:crimson_stem");
					level.removeBlockEntity(pos);
					level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess()));
					plane[0] = (HarvestPlanePart) ((IPartHost) level.getBlockEntity(pos)).getPart(Direction.EAST);
					check(helper, plane[0].tends(level, far, FarmingContent.settings.get()), "the far log was not loaded");
				})
				.thenWaitUntil(() -> {
					for (int y = 2; y <= 5; y++) {
						rig.expect(2, y, 2, Blocks.AIR);
					}
				})
				.thenExecute(() -> check(helper,
						plane[0].tends(helper.getLevel(), far, FarmingContent.settings.get()), "the far log is forgotten"))
				.thenWaitUntil(() -> MilestoneTests.expect(helper, player, Milestone.TIMBER.id(), true))
				.thenExecute(() -> player.level().getServer().getPlayerList().remove(player))
				.thenSucceed();
	}

	/** What a player threw stays theirs when they log out. */
	static void sparesDropsOfPlayersWhoLeft(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		rig.set(2, 1, 2, Blocks.STONE);
		ItemEntity[] drops = new ItemEntity[2];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					drops[0] = drop(helper, new ItemStack(Items.OAK_SAPLING), UUID.randomUUID());
					drops[1] = drop(helper, new ItemStack(Items.APPLE), null);
					rig.install(FarmingContent.treeFellerModule.get(), 1);
				})
				.thenWaitUntil(() -> check(helper, rig.stored(Items.APPLE) == 1, "the apple is not picked up"))
				.thenIdle(45)
				.thenExecute(() -> check(helper, drops[0].isAlive() && rig.stored(Items.OAK_SAPLING) == 0,
						"the sapling of a player who left was taken"))
				.thenSucceed();
	}

	/** The plane as a copy of its cable in {@code level} loads it. Nothing is placed there. */
	private static HarvestPlanePart copy(GameTestHelper helper, ServerLevel level) {
		BlockPos pos = helper.absolutePos(CABLE);
		var registries = level.registryAccess();
		BlockEntity old = helper.getLevel().getBlockEntity(pos);
		BlockEntity loaded = BlockEntity.loadStatic(pos, old.getBlockState(), old.saveWithFullMetadata(registries), registries);
		loaded.setLevel(level);
		return (HarvestPlanePart) ((IPartHost) loaded).getPart(Direction.EAST);
	}

	private static ItemEntity drop(GameTestHelper helper, ItemStack stack, UUID thrower) {
		var level = helper.getLevel();
		var at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2)));
		ItemEntity entity = new ItemEntity(level, at.x, at.y, at.z, stack, 0, 0, 0);
		if (thrower != null) {
			// A player who is not there any more is known by the id alone.
			var gone = new ItemEntity(level, at.x, at.y, at.z, stack);
			gone.setUUID(thrower);
			entity.setThrower(gone);
			gone.discard();
		}
		level.addFreshEntity(entity);
		return entity;
	}

	private PlaneMemoryTests() {
	}
}
