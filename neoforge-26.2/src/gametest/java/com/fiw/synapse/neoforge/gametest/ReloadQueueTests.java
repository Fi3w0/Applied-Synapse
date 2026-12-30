package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.QueuedCraft;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;

/** The ME Crafting Queue across a chunk reload while jobs wait for a busy CPU. */
final class ReloadQueueTests {
	private static final BlockPos QUEUE = new BlockPos(0, 1, 2);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	/**
	 * One job runs, two wait (one already sized by a finished calculation). After a reload the
	 * waiting jobs are there in the same order with the same ids, a new job gets a fresh id,
	 * and the queue goes on by itself: freeing the CPU starts the next job.
	 */
	static void waitingJobsSurvive(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		List<QueuedCraft>[] before = new List[1];
		CraftingQueueBlockEntity[] loaded = new CraftingQueueBlockEntity[1];
		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory()
							.insert(COBBLE, 32, Actionable.MODULATE, IActionSource.empty());
					check(helper, queue.enqueue(STONE, 1), "job 1 refused");
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"job 1 did not start"))
				.thenExecute(() -> check(helper, queue.enqueue(STONE, 2) && queue.enqueue(STONE, 3),
						"waiting jobs refused"))
				.thenWaitUntil(() -> check(helper, queue.queue().getFirst().estimatedBytes() > 0,
						"job 2 was never sized"))
				.thenExecute(() -> {
					before[0] = queue.queue();
					loaded[0] = (CraftingQueueBlockEntity) ReloadBusTests.reload(helper, QUEUE);
					check(helper, loaded[0].queue().equals(before[0]),
							"queue changed on reload: " + before[0] + " -> " + loaded[0].queue());
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, loaded[0].queue().size() == 2, "jobs left while the CPU is busy: "
							+ loaded[0].queue());
					check(helper, loaded[0].enqueue(STONE, 4), "job 4 refused after reload");
					long fresh = loaded[0].queue().getLast().id();
					check(helper, before[0].stream().allMatch(job -> job.id() < fresh),
							"job 4 reused an id: " + fresh + " after " + before[0]);
					CraftingQueueTests.activeGrid(helper, loaded[0]).getCraftingService().getCpus()
							.forEach(cpu -> cpu.cancelJob());
				})
				.thenWaitUntil(() -> check(helper, loaded[0].queue().size() == 2
						&& loaded[0].queue().getFirst().amount() == 3 && loaded[0].cpus().busy() == 1,
						"job 2 did not start after reload: " + loaded[0].queue()))
				.thenSucceed();
	}

	private ReloadQueueTests() {
	}
}
