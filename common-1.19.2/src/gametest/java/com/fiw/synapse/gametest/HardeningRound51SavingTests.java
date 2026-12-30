package com.fiw.synapse.gametest;

import com.fiw.synapse.security.MarkedNode;
import com.fiw.synapse.encrypted.CellSlots;
import static com.fiw.synapse.gametest.AutomationNetwork.check;
import static com.fiw.synapse.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.gametest.SecurityNetwork.DRIVE;
import static com.fiw.synapse.gametest.SecurityNetwork.STATION;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.encrypted.EncryptedCellInventory;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.gametest.HardeningRound43Tests.Changes;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.NetworkGuardService;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageWatcherNode;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEParts;

/**
 * Hardening round 51: what a machine changes by itself is written with the next save of the world. Round 43 asked
 * the same of what a player sets. Each change is made alone, so that nothing else marks the chunk.
 */
final class HardeningRound51SavingTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey BLOCK = AEItemKey.of(Items.IRON_BLOCK);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	/** An encrypted cell that gets an owner and gives items, and a device the station lets stay. */
	static void guardedNetworkMarksTheChunk(GameTestHelper helper) {
		Changes changes = new Changes(helper);
		var owner = SecurityNetwork.player(helper, "Owner");
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.asItem());
		SecurityNetwork.station(helper, STATION, owner);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					var guard = (NetworkGuardService) NetworkGuard.of(SecurityNetwork.grid(helper, terminal));
					var slots = DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE)).getInternalInventory();
					slots.setItemDirect(1, EncryptedCellTests.sealedWithIron(100));
					// AE2 opens a new cell when it is first looked at.
					cell(helper);
					guard.markCellsDirty();
					changes.make(DRIVE, "owner of the cell", guard::onServerEndTick);
					check(helper, EncryptedContent.owner.has(slots.getStackInSlot(1)), "the cell got no owner");
					changes.make(DRIVE, "items of the cell", () -> check(helper, cell(helper).extract(IRON, 5,
							Actionable.MODULATE, IActionSource.empty()) == 5, "the cell gave nothing"));

					// As a device that comes without the station's mark: nobody placed it, so it stays.
					var device = terminal.getGridNode();
					guard.removeNode(device);
					((MarkedNode) device).synapse$mark(null);
					guard.addNode(device);
					changes.make(CABLE, "device let in", guard::audit);
					changes.done();
				});
	}

	private static EncryptedCellInventory cell(GameTestHelper helper) {
		return (EncryptedCellInventory) CellSlots.cell(DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE)), 1);
	}

	/** A Stock Keeper at work: a tick of a craft, the end of it, and an item taken out of its store. */
	static void craftMarksTheChunk(GameTestHelper helper) {
		Changes changes = new Changes(helper);
		StockKeeperBlockEntity keeper = StockCraftTests.slowKeeper(helper);
		BlockPos at = StockKeeperTests.KEEPER;
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					StockCraftTests.start(helper, keeper);
					check(helper, keeper.crafterBusy(), "no craft started");
					changes.make(at, "progress of the craft", () -> keeper.tickingRequest(keeper.node().getNode(), 1));
					check(helper, keeper.crafterBusy(), "the craft was over at once");
				})
				.thenWaitUntil(() -> check(helper, keeper.store().count(BLOCK) == 1, "no block made"))
				.thenExecute(() -> {
					changes.make(at, "item taken from the store", () -> check(helper, keeper.store().extract(BLOCK, 1,
							Actionable.MODULATE, IActionSource.empty()) == 1, "the store gave nothing"));
					changes.done();
				});
	}

	/** A job that cannot be made leaves the saved queue too, or it would fail again after each start. */
	static void failedJobMarksTheChunk(GameTestHelper helper) {
		Changes changes = new Changes(helper);
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, queue.enqueue(STONE, 1), "not queued");
					var node = queue.node().getNode();
					for (int turn = 0; turn < 200 && !queue.queue().isEmpty(); turn++) {
						changes.make(new BlockPos(0, 1, 2), "failed job", () -> {
							queue.tickingRequest(node, 200);
							if (!queue.queue().isEmpty()) {
								// Nothing to write yet.
								queue.setChanged();
							}
						});
						HardeningRound50WaitingTests.planCrafts(helper.getLevel());
					}
					check(helper, queue.queue().isEmpty(), "the job did not fail");
					changes.done();
				});
	}

	/** Items a bus could not deliver, and a new signal of an emitter. */
	@SuppressWarnings("unchecked")
	static void partsMarkTheChunk(GameTestHelper helper) {
		Changes changes = new Changes(helper);
		AnalogLevelEmitterPart emitter = SecurityNetwork.build(helper,
				(IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
		RuleImportBusPart bus = HardeningRound43Tests.part(helper, Direction.SOUTH,
				(IPartItem<RuleImportBusPart>) BusContent.importBus.get(), CABLE);
		emitter.getConfig().addFilter(Items.IRON_INGOT);
		emitter.setBounds(0, 100);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					changes.make(CABLE, "items held back", () -> bus.holdBack(IRON, 5));
					var watcher = emitter.getGridNode().getService(IStorageWatcherNode.class);
					changes.make(CABLE, "signal", () -> watcher.onStackChange(IRON, 100));
					check(helper, emitter.strength() == 15, "signal " + emitter.strength());
					changes.done();
				});
	}

	private HardeningRound51SavingTests() {
	}
}
