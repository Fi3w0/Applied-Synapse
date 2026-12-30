package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.*;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.concurrent.locks.LockSupport;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;

import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEParts;

/** Ways round the drive's screen: the cells of a guarded network do not leave by hopper, minecart, TNT or wither. */
final class CellTheftTests {
	private static final BlockPos UNDER = DRIVE.below();

	private CellTheftTests() {
	}

	/** A stranger's hopper does not go under the drive, their plain blocks do. */
	static void strangersHopperRefused(GameTestHelper helper) {
		guarded(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			FakePlayer stranger = player(helper, "stranger");
			for (Item item : new Item[] { Items.HOPPER, Items.DROPPER, Items.CHEST }) {
				place(helper, stranger, item);
				check(helper, helper.getBlockState(UNDER).isAir(), "a stranger placed " + item);
			}
			place(helper, stranger, Items.COBBLESTONE);
			check(helper, helper.getBlockState(UNDER).is(Blocks.COBBLESTONE), "a stranger's cobblestone was refused");
			helper.succeed();
		});
	}

	/** The owner's own hopper still works on the drive. */
	static void ownersHopperWorks(GameTestHelper helper) {
		Player owner = guarded(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> place(helper, (FakePlayer) owner, Items.HOPPER));
		helper.runAfterDelay(BOOT_TICKS + 40, () -> {
			check(helper, !hasCell(helper), "the owner's hopper took nothing");
			helper.succeed();
		});
	}

	/** A hopper minecart below takes nothing while the network is guarded, and does once it is not. */
	static void cartTakesNothing(GameTestHelper helper) {
		guarded(helper);
		helper.setBlock(UNDER, Blocks.RAIL);
		// The test next door may share the chunk and lets go of it when it ends: the cart would stand still or be gone.
		BlockPos under = helper.absolutePos(UNDER);
		helper.onEachTick(() -> helper.getLevel().setChunkForced(under.getX() >> 4, under.getZ() >> 4, true));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenWaitUntil(() -> chunkMovesEntities(helper))
				.thenExecute(() -> helper.spawn(EntityTypes.HOPPER_MINECART, UNDER))
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, hasCell(helper), "a minecart took the cell");
					helper.setBlock(STATION, Blocks.AIR);
				})
				.thenWaitUntil(() -> check(helper, !hasCell(helper),
						"the minecart takes nothing without a station either, so this proves nothing: " + carts(helper)))
				.thenSucceed();
	}

	/** Test ticks can outrun the loading of a chunk under a heavy load. */
	private static void chunkMovesEntities(GameTestHelper helper) {
		if (!helper.getLevel().isPositionEntityTicking(helper.absolutePos(UNDER))) {
			LockSupport.parkNanos(5_000_000);
			check(helper, false, "the chunk of the minecart is still loading");
		}
	}

	/** Where the carts near the drive are and whether they collect, for a failure that does not come back. */
	private static String carts(GameTestHelper helper) {
		BlockPos under = helper.absolutePos(UNDER);
		return helper.getLevel().getEntitiesOfClass(MinecartHopper.class, new AABB(under).inflate(4)).stream()
				.map(cart -> cart.position().subtract(under.getX(), under.getY(), under.getZ()) + " enabled " + cart.isEnabled()
						+ " empty " + cart.isEmpty() + " ticked " + cart.tickCount)
				.toList() + ", rail " + helper.getBlockState(UNDER) + ", station " + helper.getBlockState(STATION);
	}

	/** TNT beside it and a wither leave the network standing; without a station TNT breaks the drive. */
	static void survivesBlasts(GameTestHelper helper) {
		guarded(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			helper.setBlock(DRIVE.south(), Blocks.GLASS);
			blast(helper);
			check(helper, hasCell(helper), "the blast took the drive");
			check(helper, helper.getBlockState(DRIVE.south()).isAir(), "the blast broke nothing at all");
			check(helper, !helper.getBlockState(CABLE).isAir(), "the blast took the cable");
			var wither = EntityTypes.WITHER.create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			check(helper, !EventHooks.onEntityDestroyBlock(wither, helper.absolutePos(DRIVE), helper.getBlockState(DRIVE)),
					"a wither may break the drive");
			helper.setBlock(STATION, Blocks.AIR);
		});
		helper.runAfterDelay(BOOT_TICKS + 20, () -> {
			blast(helper);
			check(helper, helper.getBlockState(DRIVE).isAir(), "the drive survives without a station");
			helper.succeed();
		});
	}

	private static Player guarded(GameTestHelper helper) {
		build(helper, AEParts.TERMINAL.get());
		FakePlayer owner = player(helper, "owner");
		station(helper, STATION, owner);
		helper.setBlock(UNDER, Blocks.AIR);
		helper.setBlock(UNDER.south(), Blocks.STONE);
		return owner;
	}

	/** Clicks the stone beside the free spot under the drive. */
	private static void place(GameTestHelper helper, FakePlayer player, Item item) {
		BlockPos stone = helper.absolutePos(UNDER.south());
		player.setPos(Vec3.atCenterOf(stone.above(2)));
		ItemStack stack = new ItemStack(item);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(stone), Direction.NORTH, stone, false));
	}

	private static void blast(GameTestHelper helper) {
		Vec3 at = Vec3.atCenterOf(helper.absolutePos(DRIVE.south()));
		helper.getLevel().explode(null, at.x, at.y + .5, at.z, 4, Level.ExplosionInteraction.TNT);
	}

	private static boolean hasCell(GameTestHelper helper) {
		return helper.getLevel().getBlockEntity(helper.absolutePos(DRIVE)) instanceof DriveBlockEntity drive
				&& !drive.getInternalInventory().getStackInSlot(0).isEmpty();
	}
}
