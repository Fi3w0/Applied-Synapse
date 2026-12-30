package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.List;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;

/** A plan is worked out over some ticks, and the job before it may end meanwhile. */
final class QueueStalePlanTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey SMOOTH_STONE = AEItemKey.of(Items.SMOOTH_STONE);

	/**
	 * Job 1 brings the stone job 2 needs while the plan of job 2 is on its way: that plan still
	 * misses the stone although it is there now.
	 */
	static void ingredientArrivesWhilePlanning(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 2))).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(STONE, 1)),
						List.of(new GenericStack(SMOOTH_STONE, 1))));
		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					insert(helper, queue, COBBLE);
					check(helper, queue.enqueue(STONE, 1), "job 1 refused");
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"job 1 did not start"))
				.thenExecute(() -> check(helper, queue.enqueue(SMOOTH_STONE, 1), "job 2 refused"))
				.thenWaitUntil(() -> check(helper, planning(queue), "job 2 is not being planned"))
				.thenExecute(() -> insert(helper, queue, STONE))
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"job 2 did not start: " + queue.lastStatus().getString()))
				.thenSucceed();
	}

	/** The queue keeps this to itself, and no screen shows it. */
	private static boolean planning(CraftingQueueBlockEntity queue) {
		try {
			var dispatcher = CraftingQueueBlockEntity.class.getDeclaredField("dispatcher");
			dispatcher.setAccessible(true);
			var pending = dispatcher.getType().getDeclaredField("pending");
			pending.setAccessible(true);
			return pending.get(dispatcher.get(queue)) != null;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void insert(GameTestHelper helper, CraftingQueueBlockEntity queue, AEItemKey what) {
		CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory()
				.insert(what, 1, Actionable.MODULATE, IActionSource.empty());
	}

	private QueueStalePlanTests() {
	}
}
