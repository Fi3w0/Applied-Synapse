package com.fiw.synapse.neoforge.gametest;

import java.util.List;

import com.fiw.synapse.core.queue.CraftingQueueRules;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Server game tests for the ME Crafting Queue block. */
final class CraftingQueueTests {
	private static final int BOOT_TICKS = 60;
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	private CraftingQueueTests() {
	}

	/** Job 2 waits while the single CPU runs Job 1, then automatically starts once the CPU frees up. */
	static void waitsAndStartsWhenCpuFrees(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = buildNetwork(helper);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = activeGrid(helper, queue);
					grid.getStorageService().getInventory().insert(COBBLE, 32, Actionable.MODULATE,
							IActionSource.empty());
					check(helper, queue.enqueue(STONE, 1), "failed to enqueue job 1");
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"job 1 did not start on free CPU"))
				.thenExecute(() -> {
					check(helper, queue.enqueue(STONE, 1), "failed to enqueue job 2 while CPU busy");
				})
				.thenIdle(25)
				.thenExecute(() -> {
					check(helper, queue.queue().size() == 1, "job 2 should stay queued while CPU is busy");
					// Free the CPU by cancelling job 1.
					activeGrid(helper, queue).getCraftingService().getCpus().forEach(cpu -> cpu.cancelJob());
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"job 2 did not start after CPU became free"))
				.thenSucceed();
	}

	/** Negative cases: uncraftable item rejected, missing ingredients on start fails cleanly, oversized job rejected. */
	static void rejectsUncraftableStaleAndOversized(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = buildNetwork(helper);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = activeGrid(helper, queue);
					// Negative 1: uncraftable item must be refused at enqueue time.
					check(helper, !queue.enqueue(AEItemKey.of(Items.BEDROCK), 1),
							"uncraftable bedrock was accepted");
					check(helper, queue.lastError(), "expected error status for uncraftable item");

					// Amounts out of range and unknown job ids from a client change nothing.
					check(helper, !queue.enqueue(STONE, 0), "amount 0 was accepted");
					check(helper, !queue.enqueue(STONE, -5), "negative amount was accepted");
					check(helper, !queue.enqueue(STONE, CraftingQueueRules.MAX_AMOUNT + 1), "huge amount was accepted");
					check(helper, !queue.cancel(999) && !queue.cancel(-1), "cancelled a job that does not exist");
					check(helper, !queue.move(999, 1), "moved a job that does not exist");
					check(helper, queue.queue().isEmpty(), "a refused request left a job behind");

					// Negative 2: job too big for the 1k CPU must fail instead of waiting forever.
					grid.getStorageService().getInventory().insert(COBBLE, 5000, Actionable.MODULATE,
							IActionSource.empty());
					check(helper, queue.enqueue(STONE, 5000), "oversized enqueue call failed");
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.lastError()
						&& queue.cpus().busy() == 0, "oversized job did not fail cleanly"))
				.thenExecute(() -> {
					// Negative 3: start Job 1, queue Job 2, drain all cobble while Job 2 waits, free CPU -> Job 2 fails cleanly.
					IGrid grid = activeGrid(helper, queue);
					check(helper, queue.enqueue(STONE, 1), "job 1 enqueue failed");
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"job 1 did not start"))
				.thenExecute(() -> {
					check(helper, queue.enqueue(STONE, 1), "job 2 enqueue failed");
				})
				.thenIdle(15)
				.thenExecute(() -> {
					IGrid grid = activeGrid(helper, queue);
					// Drain all remaining cobblestone while job 2 sits waiting.
					grid.getStorageService().getInventory().extract(COBBLE, 10_000, Actionable.MODULATE,
							IActionSource.empty());
					grid.getCraftingService().getCpus().forEach(cpu -> cpu.cancelJob());
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.lastError()
						&& queue.cpus().busy() == 0, "stale job without ingredients did not fail cleanly"))
				.thenExecute(() -> check(helper, queue.lastStatus().getString()
						.contains(COBBLE.getDisplayName().getString()),
						"the status does not name what is missing: " + queue.lastStatus().getString()))
				.thenSucceed();
	}

	static CraftingQueueBlockEntity buildNetwork(GameTestHelper helper) {
		return buildNetwork(helper.getLevel(), helper.absolutePos(new BlockPos(0, 1, 1)));
	}

	/** Power, a drive, one small CPU, a provider that makes stone in a chest, and the queue. */
	static CraftingQueueBlockEntity buildNetwork(ServerLevel level, BlockPos base) {
		level.setBlockAndUpdate(base, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(base.east(), AEBlocks.DRIVE.block().defaultBlockState());
		((DriveBlockEntity) level.getBlockEntity(base.east())).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		level.setBlockAndUpdate(base.east(2), AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
		BlockPos provider = base.offset(1, 0, 1);
		level.setBlockAndUpdate(provider, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
		level.setBlockAndUpdate(provider.above(), Blocks.CHEST.defaultBlockState());
		((PatternProviderBlockEntity) level.getBlockEntity(provider)).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(
						List.of(new GenericStack(COBBLE, 1)),
						List.of(new GenericStack(STONE, 1))));
		level.setBlockAndUpdate(base.south(), CraftingQueueContent.block.get().defaultBlockState());
		return (CraftingQueueBlockEntity) level.getBlockEntity(base.south());
	}


	static IGrid activeGrid(GameTestHelper helper, CraftingQueueBlockEntity queue) {
		IGrid grid = queue.node().getGrid();
		check(helper, grid != null && queue.node().isActive(), "crafting queue is not online");
		return grid;
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}
}
