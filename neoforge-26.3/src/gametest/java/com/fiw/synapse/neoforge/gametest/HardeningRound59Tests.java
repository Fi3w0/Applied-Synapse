package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;

/** Hardening round 59: save and reload, eighth pass. */
final class HardeningRound59Tests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final BlockPos QUEUE = new BlockPos(0, 1, 2);

	/** A failed job is gone from the list. Why it failed is all that is left of it, so a reload must not take that. */
	static void whyAJobFailedSurvives(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> check(helper, queue.enqueue(STONE, 3), "job refused"))
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty(), "the job did not fail"))
				.thenExecute(() -> {
					Component why = queue.lastStatus();
					check(helper, queue.lastError() && why.getString().contains(COBBLE.getDisplayName().getString()),
							"no reason given: " + why.getString());
					var loaded = (CraftingQueueBlockEntity) ReloadBusTests.reload(helper, QUEUE);
					check(helper, loaded.lastError() && loaded.lastStatus().equals(why),
							"after the reload it says: " + loaded.lastStatus() + ", error " + loaded.lastError());
				})
				.thenSucceed();
	}

	/** A refused request changes nothing but that line, so nothing else marks the chunk to be written. */
	static void aRefusalMarksTheChunk(GameTestHelper helper) {
		var changes = new HardeningRound43Tests.Changes(helper);
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					changes.make(QUEUE, "refused job", () -> queue.enqueue(COBBLE, 1));
					check(helper, queue.lastError(), "cobblestone has no pattern here");
					changes.done();
				});
	}

	private HardeningRound59Tests() {
	}
}
