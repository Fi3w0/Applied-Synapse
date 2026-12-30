package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Hardening round 46: open screens and many players on a large network. */
final class HardeningRound46Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final int LOOKS = 20;

	/** The loose amounts on the screen do not make AE2 list the whole network each tick, and still follow it. */
	static void openKeeperScreenSharesTheList(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos at = RingRig.DRIVE.east();
		helper.setBlock(at, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(TestCompat.at(helper, at));
		Player viewer = TestCompat.player(helper, GameType.SURVIVAL);
		Listings[] listings = new Listings[1];
		StockKeeperMenu[] menu = new StockKeeperMenu[1];
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, keeper.node().isActive(), "the keeper is not online");
					rig.insert(IRON, 5);
					keeper.setRuleItem(0, IRON);
					menu[0] = (StockKeeperMenu) keeper.createMenu(1, viewer.getInventory(), viewer);
					listings[0] = Listings.on(rig.grid());
				})
				.thenExecuteFor(LOOKS, () -> menu[0].broadcastChanges())
				.thenExecute(() -> {
					check(helper, listings[0].count > 0 && listings[0].count <= 3,
							"the network was listed " + listings[0].count + " times for " + LOOKS + " ticks of the screen");
					check(helper, menu[0].loose(0) == 5, "the screen shows " + menu[0].loose(0) + " of 5 iron");
					rig.insert(IRON, 7);
				})
				.thenIdle(10)
				.thenExecute(() -> check(helper, menu[0].loose(0) == 12,
						"half a second later the screen shows " + menu[0].loose(0) + " of 12 iron"))
				.thenSucceed();
	}

	/** With a stranger about, every node of the network is looked at: once for all wearers, not for each. */
	static void wearersShareOneSurvey(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ServerPlayer owner = SecurityNetwork.player(helper, "Owner46");
		BlockPos at = RingRig.DRIVE.east();
		var station = SecurityNetwork.station(helper, at, owner);
		List<ServerPlayer> wearers = new ArrayList<>();
		ServerPlayer[] stranger = new ServerPlayer[1];
		int[] seen = new int[2];
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					BlockPos near = helper.absolutePos(at);
					for (int i = 0; i < LOOKS; i++) {
						ServerPlayer wearer = SecurityNetwork.player(helper, "Wearer46_" + i);
						station.addTrusted(wearer.getUUID(), "Wearer46_" + i);
						wearer.setPos(near.getX(), near.getY(), near.getZ());
						RingContent.slot.set(wearer, rig.ring(RingContent.creativeEnergyCard.get()));
						wearers.add(wearer);
					}
					stranger[0] = TestConnections.join(helper, "Stranger46", packet -> {
					});
					stranger[0].setPos(near.getX() + 3, near.getY(), near.getZ());
				})
				.thenExecuteFor(LOOKS, () -> {
					RingService.update(wearers.get(seen[0]++));
					seen[1] += NetworkMapCollector.lastScannedNodes();
				})
				.thenExecute(() -> {
					int nodes = 0;
					for (var node : rig.grid().getNodes()) {
						nodes++;
					}
					check(helper, seen[1] >= nodes && seen[1] <= 3 * nodes, "looked at " + seen[1] + " nodes for "
							+ LOOKS + " wearers of a network with " + nodes);
					var alert = NetworkMapCollector.collect(owner, rig.grid(), rig.ring()).intrusion();
					check(helper, alert != null, "nobody was told about the stranger");
					var place = stranger[0].blockPosition();
					stranger[0].setPos(place.getX() + 500, place.getY(), place.getZ());
					check(helper, NetworkMapCollector.collect(owner, rig.grid(), rig.ring()).intrusion() == null,
							"a wearer who asked got an old answer");
				})
				.thenExecute(() -> {
					wearers.forEach(RingService::forget);
					helper.getLevel().getServer().getPlayerList().remove(stranger[0]);
				})
				.thenSucceed();
	}

	/**
	 * A regulated bus on an ME Interface is asked on every insert into its network. Once the other network
	 * has its N, that must not list all of it each time; what cannot be taken out still counts toward N.
	 */
	static void fullRegulatedBusDoesNotListTheNetwork(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.setBlock(BusNetwork.CHEST, AEBlocks.INTERFACE.block());
		BlockPos drive = BusNetwork.CHEST.east();
		helper.setBlock(drive, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(TestCompat.at(helper, drive)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(drive.east(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		MEStorage[] view = new MEStorage[1];
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(12));
					bus.setPriority(1);
				})
				.thenWaitUntil(() -> {
					bus.mountInventories((storage, priority) -> view[0] = storage);
					check(helper, view[0] != null, "the bus did not find the network");
				})
				.thenExecute(() -> {
					IGrid far = InterfaceBlockEntity.class.cast(TestCompat.at(helper, BusNetwork.CHEST)).getMainNode().getGrid();
					MEStorage there = far.getStorageService().getInventory();
					check(helper, view[0].insert(IRON, 64, Actionable.MODULATE, IActionSource.empty()) == 12,
							"the bus did not fill up to N");
					Listings listings = Listings.on(far);
					for (int i = 0; i < LOOKS; i++) {
						check(helper, view[0].insert(IRON, 64, Actionable.SIMULATE, IActionSource.empty()) == 0,
								"more than N went in");
					}
					check(helper, listings.count == 0, "the far network was listed " + listings.count + " times for "
							+ LOOKS + " refused inserts");
					there.extract(IRON, 8, Actionable.MODULATE, IActionSource.empty());
					ListedStorage.mount(far, IRON, 6);
					long room = view[0].insert(IRON, 64, Actionable.SIMULATE, IActionSource.empty());
					check(helper, room == 2, "4 and 6 that cannot be taken out leave room for 2, not " + room);
				})
				.thenSucceed();
	}

	/** A job that waits for power to start is not planned again on every look, which costs AE2 far more. */
	static void queueWithoutPowerMakesNoPlans(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		BlockPos cell = new BlockPos(0, 1, 1);
		helper.setBlock(cell, AEBlocks.ENERGY_CELL.block());
		EnergyCellBlockEntity.class.cast(TestCompat.at(helper, cell)).injectAEPower(5_000, Actionable.MODULATE);
		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					var node = queue.node().getNode();
					check(helper, node != null && node.isActive(), "the queue is not online");
					node.getGrid().getStorageService().getInventory().insert(COBBLE, 8, Actionable.MODULATE,
							IActionSource.empty());
					var before = CraftingQueueContent.settings;
					CraftingQueueContent.settings = () -> new CraftingQueueContent.Settings(8, 10, 10_000);
					try {
						check(helper, queue.enqueue(AEItemKey.of(Items.STONE), 1), "the job was not taken");
						check(helper, queue.tickingRequest(node, 1) != TickRateModulation.URGENT,
								"a plan was started without the power to run it");
						check(helper, queue.queue().size() == 1 && queue.lastError(), "the job does not wait for power");
					} finally {
						CraftingQueueContent.settings = before;
					}
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"the job did not start once there was power"))
				.thenSucceed();
	}

	private HardeningRound46Tests() {
	}
}
