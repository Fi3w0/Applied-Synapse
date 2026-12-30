package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Craft plans whose network changes between the planning and the start. */
final class BreakCraftTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	/** Enough for AE2 to finish a one-step plan, which it only works on while the world ticks. */
	private static final int PLAN_TICKS = 10;
	private static final BlockPos QUEUE = new BlockPos(0, 1, 2);
	private static final BlockPos QUEUE_CPU = new BlockPos(2, 1, 1);
	private static final BlockPos QUEUE_DRIVE = new BlockPos(1, 1, 1);

	/** The queue plans on one network and is cabled to another: the old plan must not start there. */
	static void queueChangesNetwork(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		DriveBlockEntity other = secondNetwork(helper, QUEUE);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, CraftingQueueTests.activeGrid(helper, queue), 32);
					insert(helper, other.getMainNode().getGrid(), 32);
					check(helper, queue.enqueue(STONE, 1), "job refused");
					queue.tickingRequest(queue.node().getNode(), 1);
					// Asleep, the queue holds the finished plan until the move wakes it.
					queue.node().getGrid().getTickManager().sleepDevice(queue.node().getNode());
				})
				.thenIdle(PLAN_TICKS)
				.thenExecute(() -> {
					check(helper, queue.queue().size() == 1, "the plan started before the move");
					helper.setBlock(new BlockPos(0, 1, 1), Blocks.AIR);
					helper.setBlock(new BlockPos(1, 1, 2), Blocks.AIR);
					helper.setBlock(QUEUE.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
				})
				.thenWaitUntil(() -> check(helper, queue.node().isActive()
						&& queue.node().getGrid() == other.getMainNode().getGrid(), "not on the second network"))
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty(), "the job is still queued"))
				.thenIdle(5)
				.thenExecute(() -> {
					checkNoJob(helper, other.getMainNode().getGrid());
					check(helper, queue.lastError(), "no error shown for a job this network cannot do");
				})
				.thenSucceed();
	}

	/** The same for a Stock Keeper, which starts its plan a whole pass later. */
	static void keeperChangesNetwork(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		DriveBlockEntity other = secondNetwork(helper, KEEPER);
		helper.setBlock(KEEPER.south(), AEBlocks.PATTERN_PROVIDER.block());
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(KEEPER.south())).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(COBBLE, 1)),
						List.of(new GenericStack(STONE, 1))));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, StockKeeperTests.grid(helper, keeper), 32);
					insert(helper, other.getMainNode().getGrid(), 32);
					keeper.setRuleItem(0, STONE);
					keeper.setRuleTarget(0, 5);
					keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true));
					keeper.runRules();
				})
				.thenIdle(PLAN_TICKS)
				.thenExecute(() -> {
					helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR);
					helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
					helper.setBlock(KEEPER.south(), Blocks.AIR);
					helper.setBlock(KEEPER.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
				})
				.thenWaitUntil(() -> check(helper, keeper.node().isActive()
						&& keeper.node().getGrid() == other.getMainNode().getGrid(), "not on the second network"))
				.thenIdle(5)
				.thenExecute(() -> {
					keeper.runRules();
					checkNoJob(helper, other.getMainNode().getGrid());
				})
				.thenIdle(5)
				.thenExecute(() -> checkNoJob(helper, other.getMainNode().getGrid()))
				.thenSucceed();
	}

	/** The only CPU goes away while a job is planned: the job waits for one, as it does before planning. */
	static void queueLosesCpuWhilePlanning(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, CraftingQueueTests.activeGrid(helper, queue), 32);
					check(helper, queue.enqueue(STONE, 1), "job refused");
					queue.tickingRequest(queue.node().getNode(), 1);
					helper.setBlock(QUEUE_CPU, Blocks.AIR);
				})
				.thenIdle(60)
				.thenExecute(() -> {
					check(helper, queue.queue().size() == 1, "the job was dropped: " + queue.lastStatus().getString());
					helper.setBlock(QUEUE_CPU, AEBlocks.CRAFTING_STORAGE_1K.block());
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"the job did not start on the new CPU"))
				.thenSucceed();
	}

	/**
	 * Someone takes the only cobblestone after the queue planned with it. More can be crafted from
	 * gravel, so the job is planned again instead of dropped.
	 */
	static void ingredientsMoveWhilePlanning(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		AEItemKey gravel = AEItemKey.of(Items.GRAVEL);
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 2))).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(gravel, 1)),
						List.of(new GenericStack(COBBLE, 1))));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = CraftingQueueTests.activeGrid(helper, queue);
					insert(helper, grid, 1);
					grid.getStorageService().getInventory().insert(gravel, 8, Actionable.MODULATE, IActionSource.empty());
					check(helper, queue.enqueue(STONE, 1), "job refused");
					queue.tickingRequest(queue.node().getNode(), 1);
					grid.getTickManager().sleepDevice(queue.node().getNode());
				})
				.thenIdle(PLAN_TICKS)
				.thenExecute(() -> {
					IGrid grid = CraftingQueueTests.activeGrid(helper, queue);
					check(helper, queue.queue().size() == 1, "the plan started too soon");
					grid.getStorageService().getInventory().extract(COBBLE, 1, Actionable.MODULATE, IActionSource.empty());
					grid.getTickManager().wakeDevice(queue.node().getNode());
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty(), "the job is still queued"))
				.thenExecute(() -> check(helper, !queue.lastError() && queue.cpus().busy() == 1,
						"the job was dropped: " + queue.lastStatus().getString()))
				.thenSucceed();
	}

	/** After a restart the drives may load after the queue: its jobs wait a moment before they are judged. */
	static void queueLoadsBeforeTheDrive(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		CraftingQueueBlockEntity[] loaded = new CraftingQueueBlockEntity[1];
		ItemStack[] cell = new ItemStack[1];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, CraftingQueueTests.activeGrid(helper, queue), 32);
					check(helper, queue.enqueue(STONE, 1), "job refused");
					var drive = DriveBlockEntity.class.cast(helper.getBlockEntity(QUEUE_DRIVE));
					drive.saveWithFullMetadata(helper.getLevel().registryAccess());
					cell[0] = drive.getInternalInventory().getStackInSlot(0).copy();
					drive.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					loaded[0] = (CraftingQueueBlockEntity) ReloadBusTests.reload(helper, QUEUE);
				})
				.thenWaitUntil(() -> check(helper, loaded[0].node().isActive(), "the queue is not online"))
				.thenIdle(30)
				.thenExecute(() -> {
					check(helper, loaded[0].queue().size() == 1,
							"the job was dropped: " + loaded[0].lastStatus().getString());
					DriveBlockEntity.class.cast(helper.getBlockEntity(QUEUE_DRIVE)).getInternalInventory()
							.setItemDirect(0, cell[0]);
				})
				.thenWaitUntil(() -> check(helper, loaded[0].queue().isEmpty() && loaded[0].cpus().busy() == 1,
						"the job did not start once the drive was back"))
				.thenSucceed();
	}

	/** Power, a drive and a CPU two blocks above {@code machine}, with nothing linking them to it yet. */
	private static DriveBlockEntity secondNetwork(GameTestHelper helper, BlockPos machine) {
		BlockPos power = machine.above(2);
		helper.setBlock(power, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(power.east(), AEBlocks.DRIVE.block());
		helper.setBlock(power.north(), AEBlocks.CRAFTING_STORAGE_1K.block());
		DriveBlockEntity drive = DriveBlockEntity.class.cast(helper.getBlockEntity(power.east()));
		drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		return drive;
	}

	private static void insert(GameTestHelper helper, IGrid grid, long cobble) {
		long done = grid.getStorageService().getInventory().insert(COBBLE, cobble, Actionable.MODULATE,
				IActionSource.empty());
		check(helper, done == cobble, "inserted " + done);
	}

	private static void checkNoJob(GameTestHelper helper, IGrid grid) {
		var cpus = grid.getCraftingService().getCpus();
		check(helper, !cpus.isEmpty(), "the second network has no CPU");
		check(helper, cpus.stream().noneMatch(ICraftingCPU::isBusy),
				"a CPU runs a job whose pattern is on another network");
	}

	private BreakCraftTests() {
	}
}
