package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.stacks.AEItemKey;
import appeng.hooks.ticking.TickHandler;

/** Hardening round 50: machines whose chunk nobody needs any more, before the server gets to unload it. */
final class HardeningRound50WaitingTests {
	/**
	 * In a chunk that waits to unload, which on a busy server takes a while, Minecraft notes no change any more.
	 * A Stock Keeper that goes on there has its blocks saved and the ingots they were made of still in the drive.
	 */
	static void keeperRestsWhileItsChunkWaitsToUnload(GameTestHelper helper) {
		AEItemKey ingot = AEItemKey.of(Items.IRON_INGOT);
		AEItemKey block = AEItemKey.of(Items.IRON_BLOCK);
		ChaosSite site = new ChaosSite(helper.getLevel(), 600);
		site.build();
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					site.keeper().setRuleItem(0, ingot);
					site.keeper().runRules();
				})
				.thenWaitUntil(() -> check(helper, !site.keeper().crafterBusy() && site.keeper().store().count(block) == 2,
						"made " + site.keeper().store().entries()))
				.thenExecute(() -> {
					StockKeeperBlockEntity keeper = site.keeper();
					Map<String, Long> before = site.count();
					site.loadHome(false);
					site.loadFar(false);
					waitToUnload(helper, keeper.getBlockPos());
					long given = keeper.store().extract(block, 1, Actionable.MODULATE, IActionSource.empty());
					work(helper.getLevel(), keeper, keeper.node().getNode(), false);
					// Any look at a block there makes the chunk count as loaded for a moment.
					work(helper.getLevel(), keeper, keeper.node().getNode(), true);
					boolean crafting = keeper.crafterBusy();
					long blocks = keeper.store().count(block);
					site.loadHome(true);
					site.loadFar(true);
					check(helper, given == 0, "gave out what is saved inside it");
					check(helper, !crafting && blocks == 2, "went on crafting: " + blocks + " blocks");
					check(helper, before.equals(site.count()), "items changed from " + before + " to " + site.count());
				})
				.thenWaitUntil(() -> check(helper, site.keeper().store().count(block) > 2, "did not go on when needed again"))
				.thenExecute(site::clear)
				.thenSucceed();
	}

	/** The same for the Crafting Queue: a job it starts there is still in the saved queue and would be made twice. */
	static void queueRestsWhileItsChunkWaitsToUnload(GameTestHelper helper) {
		AEItemKey stone = AEItemKey.of(Items.STONE);
		ServerLevel level = helper.getLevel();
		ChunkPos chunk = new ChunkPos(2500, 3000);
		level.getChunkSource().addRegionTicket(TicketType.FORCED, chunk, 2, chunk);
		level.getChunk(chunk.x, chunk.z);
		BlockPos base = new BlockPos(chunk.getMinBlockX() + 4, 64, chunk.getMinBlockZ() + 4);
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(level, base);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					queue.node().getGrid().getStorageService().getInventory().insert(AEItemKey.of(Items.COBBLESTONE), 32,
							Actionable.MODULATE, IActionSource.empty());
					check(helper, queue.enqueue(stone, 1), "not queued: " + queue.lastStatus().getString());
					level.getChunkSource().removeRegionTicket(TicketType.FORCED, chunk, 2, chunk);
					waitToUnload(helper, queue.getBlockPos());
					work(level, queue, queue.node().getNode(), false);
					int left = queue.queue().size();
					level.getChunkSource().addRegionTicket(TicketType.FORCED, chunk, 2, chunk);
					check(helper, left == 1, "started the job");
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"did not start the job when needed again"))
				.thenExecute(() -> {
					BlockPos.betweenClosed(base, base.offset(2, 2, 2)).forEach(pos -> level.setBlock(pos,
							Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS));
					level.getChunkSource().removeRegionTicket(TicketType.FORCED, chunk, 2, chunk);
				})
				.thenSucceed();
	}

	/** Lets go of the chunks without a ticket, but leaves the server no time to unload them. */
	private static void waitToUnload(GameTestHelper helper, BlockPos pos) {
		for (int turn = 0; turn < 50 && helper.getLevel().isLoaded(pos); turn++) {
			helper.getLevel().getChunkSource().tick(() -> false, false);
		}
		check(helper, !helper.getLevel().isLoaded(pos), "the chunk is still needed");
	}

	/** Many turns on the network, with AE2's own turns on the crafting plans between them. */
	private static void work(ServerLevel level, IGridTickable device, IGridNode node, boolean look) {
		BlockPos pos = ((BlockEntity) device).getBlockPos();
		for (int turn = 0; turn < 100; turn++) {
			if (look) {
				level.getBlockState(pos);
			}
			device.tickingRequest(node, 20);
			planCrafts(level);
		}
	}

	/** One of AE2's own turns on the crafting plans. */
	static void planCrafts(ServerLevel level) {
		try {
			Method plans = TickHandler.class.getDeclaredMethod("simulateCraftingJobs", LevelAccessor.class);
			plans.setAccessible(true);
			plans.invoke(TickHandler.instance(), level);
			LockSupport.parkNanos(1_000_000);
		} catch (ReflectiveOperationException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private HardeningRound50WaitingTests() {
	}
}
