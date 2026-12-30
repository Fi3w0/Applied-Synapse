package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.CraftingQueueMenu;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;
import appeng.parts.reporting.ItemTerminalPart;

/** A job a player puts in the ME Crafting Queue is that player's job once it runs. */
final class QueueHistoryTests {
	private static final BlockPos QUEUE = SecurityNetwork.DRIVE.above();
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	private QueueHistoryTests() {
	}

	/** The craft history names who queued it, also after a reload; a job queued by nobody is not logged. */
	static void queuedCraftIsLogged(GameTestHelper helper) {
		ItemTerminalPart terminal = CraftHistoryTests.build(helper);
		helper.setBlock(QUEUE, CraftingQueueContent.block.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "Owner");
		SecurityStationBlockEntity station = SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		CraftingQueueBlockEntity[] queue = new CraftingQueueBlockEntity[1];
		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, terminal, AEItemKey.of(Items.COBBLESTONE), 10);
					queue[0] = CraftingQueueBlockEntity.class.cast(helper.getBlockEntity(QUEUE));
					check(helper, queue[0].enqueue(STONE, 1), "job without a player refused");
				})
				.thenWaitUntil(() -> check(helper, queue[0].cpus().busy() == 1, "job 1 did not start"))
				.thenExecute(() -> {
					check(helper, station.log().lines().isEmpty(), "logged " + station.log().lines());
					var menu = new CraftingQueueMenu(1, owner.getInventory(), queue[0]);
					check(helper, menu.enqueue(STONE, 2), "the owner's job was refused");
					queue[0] = (CraftingQueueBlockEntity) ReloadBusTests.reload(helper, QUEUE);
				})
				.thenIdle(20)
				.thenExecute(() -> cancelAll(helper, terminal))
				.thenWaitUntil(() -> check(helper, queue[0].queue().isEmpty() && queue[0].cpus().busy() == 1,
						"the owner's job did not start: " + queue[0].queue()))
				.thenExecute(() -> {
					check(helper, station.log().lines().size() == 1, "logged " + station.log().lines());
					var line = station.log().lines().getFirst();
					check(helper, line.action() == LogEntry.Action.CRAFT && line.state() == LogEntry.CraftState.REQUESTED
							&& line.key().equals(STONE) && line.amount() == 2
							&& line.player().equals(owner.getUUID()), "logged " + line);
					cancelAll(helper, terminal);
					check(helper, station.log().lines().getFirst().state() == LogEntry.CraftState.CANCELLED,
							"state " + station.log().lines().getFirst().state());
				})
				.thenSucceed();
	}

	private static void cancelAll(GameTestHelper helper, ItemTerminalPart terminal) {
		SecurityNetwork.grid(helper, terminal).getCraftingService().getCpus().forEach(cpu -> cpu.cancelJob());
	}
}
