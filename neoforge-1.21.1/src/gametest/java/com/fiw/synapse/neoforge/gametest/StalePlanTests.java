package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;
import java.util.Set;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;

/** Plans whose network changes before they start. See also {@link BreakCraftTests}. */
final class StalePlanTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey GRAVEL = AEItemKey.of(Items.GRAVEL);
	private static final BlockPos PROVIDER = new BlockPos(1, 1, 2);
	/** AE2 works on a plan only while the world ticks. */
	private static final int PLAN_TICKS = 10;

	/** Half of the ingredients is taken after the plan. AE2 deletes what it cannot give back, so it must not start. */
	static void planShortOfIngredients(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		BlockPos at = new BlockPos(0, 2, 1);
		helper.setBlock(at, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(at));
		// The keeper's own store gives but takes nothing, and there is no other storage.
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1))).getInternalInventory()
				.setItemDirect(0, ItemStack.EMPTY);
		keeper.store().add(COBBLE, 2);
		planned(helper, queue, () -> check(helper, queue.enqueue(STONE, 2), "job refused"), () -> {
			long taken = CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory().extract(COBBLE, 1,
					Actionable.MODULATE, IActionSource.empty());
			check(helper, taken == 1, "took " + taken);
		})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty(), "the job is still queued"))
				.thenExecute(() -> {
					check(helper, queue.lastError(), "no error shown");
					check(helper, keeper.store().count(COBBLE) == 1, "the last cobblestone is gone");
				})
				.thenSucceed();
	}

	/** The pattern leaves after the plan. The job must not take a CPU it can never leave. */
	static void planWithoutItsPattern(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		planned(helper, queue, () -> {
			insert(helper, queue, COBBLE, 8);
			check(helper, queue.enqueue(STONE, 1), "job refused");
		}, () -> PatternProviderBlockEntity.class.cast(helper.getBlockEntity(PROVIDER)).getLogic().getPatternInv()
				.setItemDirect(0, ItemStack.EMPTY))
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty(), "the job is still queued"))
				.thenIdle(5)
				.thenExecute(() -> {
					check(helper, queue.cpus().busy() == 0, "a CPU works on a job nobody can do");
					check(helper, queue.lastError(), "no error shown");
				})
				.thenSucceed();
	}

	/** What was to be emitted for the job cannot come any more. */
	static void planWithoutItsEmitter(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		ICraftingProvider emitter = new ICraftingProvider() {
			@Override
			public List<IPatternDetails> getAvailablePatterns() {
				return List.of();
			}

			@Override
			public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
				return false;
			}

			@Override
			public boolean isBusy() {
				return false;
			}

			@Override
			public Set<AEKey> getEmitableItems() {
				return Set.of(COBBLE);
			}
		};
		planned(helper, queue, () -> {
			CraftingQueueTests.activeGrid(helper, queue).getCraftingService().addGlobalCraftingProvider(emitter);
			check(helper, queue.enqueue(STONE, 1), "job refused");
		}, () -> CraftingQueueTests.activeGrid(helper, queue).getCraftingService().removeGlobalCraftingProvider(emitter))
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty(), "the job is still queued"))
				.thenExecute(() -> check(helper, queue.lastError() && queue.cpus().busy() == 0, "the job was started"))
				.thenSucceed();
	}

	/** A job moved to the front while the old first one is being planned starts first. */
	static void queueOrderChangesWhilePlanning(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(PROVIDER)).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(GRAVEL, 1)),
						List.of(new GenericStack(COBBLE, 1))));
		planned(helper, queue, () -> {
			insert(helper, queue, COBBLE, 8);
			insert(helper, queue, GRAVEL, 8);
			check(helper, queue.enqueue(STONE, 1) && queue.enqueue(COBBLE, 1), "job refused");
		}, () -> check(helper, queue.move(queue.queue().get(1).id(), -1), "not moved"))
				.thenWaitUntil(() -> check(helper, queue.cpus().busy() == 1, "nothing started"))
				.thenExecute(() -> {
					var first = CraftingQueueTests.activeGrid(helper, queue).getCraftingService().getCpus().stream()
							.map(ICraftingCPU::getJobStatus).filter(job -> job != null).findFirst().orElseThrow();
					check(helper, first.crafting().what().equals(COBBLE), "started " + first.crafting().what());
				})
				.thenSucceed();
	}

	/** Lets the queue make its plan, changes something while it sleeps, and wakes it. */
	private static GameTestSequence planned(GameTestHelper helper,
			CraftingQueueBlockEntity queue, Runnable before, Runnable change) {
		return helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					before.run();
					queue.tickingRequest(queue.node().getNode(), 1);
					CraftingQueueTests.activeGrid(helper, queue).getTickManager().sleepDevice(queue.node().getNode());
				})
				.thenIdle(PLAN_TICKS)
				.thenExecute(() -> {
					check(helper, queue.cpus().busy() == 0, "started too soon");
					change.run();
				})
				.thenIdle(2)
				.thenExecute(() -> CraftingQueueTests.activeGrid(helper, queue).getTickManager()
						.wakeDevice(queue.node().getNode()));
	}

	private static void insert(GameTestHelper helper, CraftingQueueBlockEntity queue, AEItemKey key, long amount) {
		IGrid grid = CraftingQueueTests.activeGrid(helper, queue);
		long done = grid.getStorageService().getInventory().insert(key, amount, Actionable.MODULATE, IActionSource.empty());
		check(helper, done == amount, "inserted " + done);
	}

	private StalePlanTests() {
	}
}
