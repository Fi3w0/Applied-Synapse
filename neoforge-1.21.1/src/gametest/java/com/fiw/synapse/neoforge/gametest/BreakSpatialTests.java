package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.machine.MachineBlock;
import com.fiw.synapse.machine.NetworkBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.spatial.SpatialStorageHelper;

/** Blocks moved by AE2's Spatial IO, which swaps two areas without breaking anything in them. */
final class BreakSpatialTests {
	private static final BlockPos AWAY = new BlockPos(0, 0, 10);
	private static final BlockPos QUEUE = new BlockPos(2, 1, 2);
	private static final BlockPos STATION = new BlockPos(1, 1, 2);
	private static final BlockPos HOLO = new BlockPos(3, 1, 2);
	private static final BlockPos PYLON = new BlockPos(1, 2, 1);
	private static final AEItemKey INGOT = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_BLOCK);

	/** A whole network goes there in the middle of a craft, and comes back: nothing lost, nothing doubled. */
	static void wholeNetwork(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		helper.setBlock(QUEUE, CraftingQueueContent.block.get());
		helper.setBlock(HOLO, HoloContent.block.get());
		helper.setBlock(PYLON, PylonContent.block.get());
		var owner = SecurityNetwork.player(helper, "Mover");
		var key = SecurityNetwork.station(helper, STATION, owner).key();
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					StockKeeperTests.grid(helper, keeper).getStorageService().getInventory()
							.insert(INGOT, 200, Actionable.MODULATE, IActionSource.empty());
					keeper.setRuleItem(0, INGOT);
					keeper.setRuleTarget(0, 0);
				})
				.thenWaitUntil(() -> check(helper, keeper.crafterBusy(), "no craft yet"))
				.thenExecute(() -> swap(helper))
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					works(helper, AWAY);
					var station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(STATION.offset(AWAY)));
					check(helper, station.key().equals(key) && station.isOwner(owner), "the station forgot its owner");
					check(helper, station.status() == SecurityStationBlockEntity.Status.GUARDING,
							"the station is " + station.status());
					check(helper, helper.getBlockState(StockKeeperTests.KEEPER).isAir(), "a keeper stayed behind");
					swap(helper);
				})
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> works(helper, BlockPos.ZERO))
				.thenWaitUntil(() -> {
					var back = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(StockKeeperTests.KEEPER));
					check(helper, back.store().count(IRON) == 20, "blocks stored " + back.store().count(IRON));
				})
				.thenSucceed();
	}

	private static void works(GameTestHelper helper, BlockPos at) {
		for (BlockPos pos : new BlockPos[] { StockKeeperTests.KEEPER, QUEUE, STATION, HOLO, PYLON }) {
			var machine = NetworkBlockEntity.class.cast(helper.getBlockEntity(pos.offset(at)));
			check(helper, machine.node().isActive(), machine.getDisplayName().getString() + " is not active");
		}
		var keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(StockKeeperTests.KEEPER.offset(at)));
		check(helper, INGOT.equals(keeper.rules().item(0)), "the rule was lost");
		check(helper, keeper.getUpgrades().getInstalledUpgrades(AEItems.SPEED_CARD) == 4, "the Speed Cards were lost");
		long blocks = StockKeeperTests.stored(helper, keeper, IRON);
		long ingots = StockKeeperTests.stored(helper, keeper, INGOT);
		check(helper, blocks * 9 + ingots == 200 || keeper.crafterBusy() && blocks * 9 + ingots < 200, blocks + " blocks and " + ingots + " ingots from 200 ingots");
		check(helper, helper.getEntities(EntityType.ITEM, StockKeeperTests.KEEPER.offset(at), 5).isEmpty(),
				"items on the ground");
	}

	/** A lamp that goes out must not wake the CPU beside it, whose block entity Spatial IO has just taken. */
	static void lampTellsNoNeighbour(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					BlockPos cpu = helper.absolutePos(new BlockPos(3, 1, 1));
					var chunk = helper.getLevel().getChunkAt(cpu);
					check(helper, chunk.getBlockEntities().containsKey(cpu), "no CPU beside the keeper");
					chunk.removeBlockEntity(cpu);
					boolean lit = keeper.getBlockState().getValue(MachineBlock.POWERED);
					MachineBlock.showPowered(keeper, !lit);
					check(helper, helper.getBlockState(StockKeeperTests.KEEPER).getValue(MachineBlock.POWERED) != lit,
							"the lamp did not change");
					check(helper, !chunk.getBlockEntities().containsKey(cpu), "the CPU's block entity came back");
					helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
				})
				.thenSucceed();
	}

	/** The Security Station goes there alone: what it kept out joins, as when it is broken. */
	static void stationAlone(GameTestHelper helper) {
		IPart cable = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		var owner = SecurityNetwork.player(helper, "Owner");
		SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		IPart[] stranger = new IPart[1];
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> stranger[0] = SecurityNetwork.cable(helper, SecurityNetwork.CABLE.south(),
						SecurityNetwork.player(helper, "Stranger")))
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, stranger[0].getGridNode().getGrid() != cable.getGridNode().getGrid(),
							"the station let a stranger's cable in");
					BlockPos from = helper.absolutePos(SecurityNetwork.STATION);
					BlockPos to = from.offset(AWAY);
					SpatialStorageHelper.getInstance().swapRegions(helper.getLevel(), from.getX(), from.getY(),
							from.getZ(), helper.getLevel(), to.getX(), to.getY(), to.getZ(), 0, 0, 0);
					check(helper, helper.getBlockState(SecurityNetwork.STATION).is(Blocks.AIR), "the station is still there");
				})
				.thenIdle(20)
				.thenExecute(() -> check(helper,
						stranger[0].getGridNode().getGrid() == cable.getGridNode().getGrid(),
						"the cable stays cut off with the station gone"))
				.thenSucceed();
	}

	/** Swaps the area of the test network with an empty one, as a Spatial IO Port does. */
	private static void swap(GameTestHelper helper) {
		BlockPos from = helper.absolutePos(new BlockPos(0, 1, 0));
		BlockPos to = from.offset(AWAY);
		SpatialStorageHelper.getInstance().swapRegions(helper.getLevel(), from.getX(), from.getY(), from.getZ(),
				helper.getLevel(), to.getX(), to.getY(), to.getZ(), 4, 3, 3);
	}

	private BreakSpatialTests() {
	}
}
