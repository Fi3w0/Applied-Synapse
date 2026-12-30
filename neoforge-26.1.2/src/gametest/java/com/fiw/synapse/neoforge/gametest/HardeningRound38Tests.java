package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.grid.NetworkList;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

/** Hardening round 38: what many devices on a large network cost each tick. */
final class HardeningRound38Tests {
	private static final AEItemKey DIAMOND = AEItemKey.of(Items.DIAMOND);
	private static final int LOOKS = 20;
	private static final int PILLAR = 40;

	/** Buses with nothing to send do not each make AE2 list the whole network, and still find what comes in. */
	static void idleExportBusesShareOneList(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:diamond", true)));
		Listings listings = new Listings();
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.grid(helper, bus).getStorageService()
							.addGlobalStorageProvider(mounts -> mounts.mount(listings));
					bus.tickingRequest(bus.getGridNode(), 5);
					listings.count = 0;
				})
				// One look a tick is what sixty idle buses come to.
				.thenExecuteFor(LOOKS, () -> bus.tickingRequest(bus.getGridNode(), 5))
				.thenExecute(() -> {
					check(helper, listings.count > 0 && listings.count <= 3,
							"the network was listed " + listings.count + " times for " + LOOKS + " idle looks");
					BusNetwork.insert(helper, bus, DIAMOND, 3);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					bus.tickingRequest(bus.getGridNode(), 5);
					check(helper, BusNetwork.inChest(helper, Items.DIAMOND) == 3, "the new diamonds were not seen");
				})
				.thenSucceed();
	}

	/** A bus that starts work, as on a redstone pulse, does not go by what another bus saw before the items came. */
	static void wokenExportBusReadsAnew(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		var filter = BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:diamond", true));
		bus.getUpgrades().addItems(filter.copy());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().extractItem(0, 1, false);
					bus.tickingRequest(bus.getGridNode(), 5);
					// Another device looks just before the diamonds come.
					NetworkList.of(BusNetwork.grid(helper, bus), helper.getLevel().getGameTime(), 0);
				})
				.thenIdle(1)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, DIAMOND, 3);
				})
				.thenIdle(1)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(filter.copy());
					bus.tickingRequest(bus.getGridNode(), 5);
					check(helper, BusNetwork.inChest(helper, Items.DIAMOND) == 3, "the first operation missed the diamonds");
				})
				.thenSucceed();
	}

	/** Every wearer with the HUD card gets an update each second, all in different ticks: they share a list too. */
	static void ringWearersShareOneList(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		Listings listings = new Listings();
		List<Player> wearers = new ArrayList<>();
		int[] next = new int[1];
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					rig.insert(Items.ARROW, 5);
					rig.grid().getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(listings));
					for (int i = 0; i < LOOKS; i++) {
						wearers.add(rig.wearer(rig.ring(RingRig.card(RingCard.HUD), RingContent.creativeEnergyCard.get())));
					}
				})
				.thenExecuteFor(LOOKS, () -> RingService.update(wearers.get(next[0]++)))
				.thenExecute(() -> {
					check(helper, listings.count > 0 && listings.count <= 3,
							"the network was listed " + listings.count + " times for " + LOOKS + " wearers");
					rig.insert(Items.ARROW, 5);
				})
				.thenIdle(1)
				.thenExecute(() -> {
					check(helper, RingService.refresh(wearers.getFirst()).network().arrows() == 10,
							"a wearer who pressed something got an old count");
					wearers.forEach(RingService::forget);
				})
				.thenSucceed();
	}

	/** AE2's terminal asks this for every craftable of the network, each tick and for each open screen. */
	static void publicCheckMakesNoCopies(GameTestHelper helper) {
		@SuppressWarnings("unchecked")
		CommunityTerminalPart terminal = SecurityNetwork.build(helper,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		var keys = HardeningPerfScaleTests.manyKeys(1_000);
		for (int slot = 0; slot < CommunityTerminalPart.PUBLIC_SLOTS; slot++) {
			terminal.publicConfig().setStack(slot, new GenericStack(keys.get(slot), 1));
		}
		long bytes = PerfMeter.bytes(() -> keys.forEach(terminal::isPublic));
		check(helper, bytes < 10_000, "asking for 1000 items allocates " + bytes + " bytes");
		check(helper, terminal.isPublic(keys.get(35)) && !terminal.isPublic(keys.get(36)), "wrong public items");
		terminal.publicConfig().setStack(35, new GenericStack(keys.get(36), 1));
		check(helper, !terminal.isPublic(keys.get(35)) && terminal.isPublic(keys.get(36)), "the old public list is still used");
		terminal.publicConfig().clear();
		check(helper, terminal.publicKeys().isEmpty() && !terminal.isPublic(keys.get(0)), "a cleared list still shows items");
		helper.succeed();
	}

	/** More bare trunks than the plane used to remember: each is walked once, not again on every look. */
	static void planeRemembersEveryPillar(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 5), Direction.EAST, true);
		for (int x = 2; x <= 10; x += 2) {
			for (int z = 1; z <= 9; z += 2) {
				for (int y = 2; y < 2 + PILLAR; y++) {
					rig.set(x, y, z, Blocks.OAK_LOG);
				}
			}
		}
		rig.install(FarmingContent.rangeCard.get(), 4);
		rig.install(FarmingContent.treeFellerModule.get(), 1);
		helper.startSequence()
				.thenWaitUntil(() -> rig.check(rig.plane.isActive(), "the plane is not active"))
				.thenExecute(() -> {
					rig.plane.upgradesChanged();
					long before = rig.plane.treeScanCount();
					rig.plane.tickingRequest(rig.plane.getGridNode(), 20);
					long first = rig.plane.treeScanCount() - before;
					rig.check(first == 25, "looked at " + first + " of 25 trunks");
					rig.plane.tickingRequest(rig.plane.getGridNode(), 20);
					long again = rig.plane.treeScanCount() - before - first;
					rig.check(again == 0, again + " trunks were walked again a moment later");
				})
				.thenSucceed();
	}

	private HardeningRound38Tests() {
	}
}
