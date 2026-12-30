package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.integration.NetworkMarkerKind;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.WatchdogReport;
import com.fiw.synapse.filter.KeyFactsAdapter;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Large-network and hot-path performance tests for filters, buses, map, holo, pylon and watchdog. */
final class HardeningPerfScaleTests {
	private static final int BOOT_TICKS = 50;
	private static final Item[] FIFTEEN_ITEMS = {
			Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.COAL, Items.DIAMOND,
			Items.EMERALD, Items.REDSTONE, Items.LAPIS_LAZULI, Items.QUARTZ, Items.AMETHYST_SHARD,
			Items.FLINT, Items.CLAY_BALL, Items.BRICK, Items.NETHER_BRICK, Items.PAPER
	};

	private HardeningPerfScaleTests() {
	}

	/** This many different items, told apart by their name. */
	static List<AEItemKey> manyKeys(int count) {
		List<AEItemKey> keys = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			ItemStack named = new ItemStack(Items.IRON_INGOT);
			named.set(DataComponents.CUSTOM_NAME, Component.literal("n" + i));
			keys.add(AEItemKey.of(named));
		}
		return keys;
	}

	/**
	 * Exact tag rules must not materialize full tag sets, KeyRuleFilter must not wipe hot entries
	 * past MAX_REMEMBERED, and a Rule Storage Bus facing air must SLEEP until a block is placed.
	 */
	static void busFilterLruTagsAndStorageSleep(GameTestHelper helper) {
		// Part A: Exact tag match on item and fluid avoids building full tag sets.
		KeyRuleFilter exactTag = new KeyRuleFilter(new RuleFilter(List.of(
				Rule.of(RuleKind.TAG, "#c:ingots", true),
				Rule.of(RuleKind.TAG, "#minecraft:water", true)), false));
		long buildsBefore = KeyFactsAdapter.tagSetBuilds();
		check(helper, exactTag.allows(AEItemKey.of(Items.IRON_INGOT)), "exact item tag failed");
		check(helper, !exactTag.allows(AEItemKey.of(Items.DIRT)), "exact item tag false positive");
		check(helper, exactTag.allows(AEFluidKey.of(Fluids.WATER)), "exact fluid tag failed");
		check(helper, !exactTag.allows(AEFluidKey.of(Fluids.LAVA)), "exact fluid tag false positive");
		check(helper, KeyFactsAdapter.tagSetBuilds() == buildsBefore,
				"exact tag checks built " + (KeyFactsAdapter.tagSetBuilds() - buildsBefore) + " full tag sets");

		// Wildcard tag rules still work.
		KeyRuleFilter wildcard = new KeyRuleFilter(new RuleFilter(List.of(
				Rule.of(RuleKind.TAG, "#c:ingot*", true)), false));
		check(helper, wildcard.allows(AEItemKey.of(Items.GOLD_INGOT)), "wildcard tag failed");

		// Part B: LRU keeps hot keys cached past MAX_REMEMBERED instead of wiping the entire cache.
		KeyRuleFilter lru = new KeyRuleFilter(new RuleFilter(List.of(
				Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true)), false));
		int total = KeyRuleFilter.MAX_REMEMBERED + 32;
		List<AEItemKey> recent = new ArrayList<>(32);
		for (int i = 0; i < total; i++) {
			ItemStack named = new ItemStack(Items.IRON_INGOT);
			named.set(DataComponents.CUSTOM_NAME, Component.literal("k" + i));
			AEItemKey key = AEItemKey.of(named);
			check(helper, lru.allows(key), "lru key denied");
			if (i >= total - 32) {
				recent.add(key);
			}
		}
		long evalsBefore = lru.evaluations();
		for (AEItemKey key : recent) {
			check(helper, lru.allows(key), "recent key denied");
		}
		check(helper, lru.evaluations() == evalsBefore,
				"KeyRuleFilter wiped hot keys past MAX_REMEMBERED: " + (lru.evaluations() - evalsBefore) + " misses");

		// A big network goes by in the same order again and again; the second round is all remembered.
		KeyRuleFilter cycle = new KeyRuleFilter(new RuleFilter(List.of(
				Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true)), false));
		List<AEItemKey> network = manyKeys(12_000);
		network.forEach(cycle::allows);
		long firstRound = cycle.evaluations();
		network.forEach(cycle::allows);
		check(helper, firstRound == network.size() && cycle.evaluations() == firstRound,
				"a second round over " + network.size() + " keys asked the rules "
						+ (cycle.evaluations() - firstRound) + " times");

		// Part C: Rule Storage Bus facing air sleeps, then wakes when a chest is placed in front of it.
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos busPos = new BlockPos(1, 1, 1);
		BlockPos chestPos = new BlockPos(2, 1, 1);
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(busPos), null, null,
				AEParts.GLASS_CABLE.item(AEColor.CYAN));
		RuleStorageBusPart storageBus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(busPos),
				Direction.EAST, null, BusContent.storageBus.get());
		check(helper, storageBus != null, "storage bus not placed");
		storageBus.getUpgrades().addItems(BusNetwork.filterCard(false,
				Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true)));

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, storageBus.getMainNode().isOnline(), "storage bus not online");
					TickRateModulation airMod = storageBus.tickingRequest(storageBus.getMainNode().getNode(), 20);
					check(helper, airMod == TickRateModulation.SLEEP,
							"Rule Storage Bus facing air should SLEEP, got " + airMod);
					helper.setBlock(chestPos, Blocks.CHEST);
					ChestBlockEntity.class.cast(helper.getBlockEntity(chestPos)).setItem(0, new ItemStack(Items.IRON_INGOT, 16));
				})
				.thenWaitUntil(() -> {
					long iron = storageBus.getMainNode().getGrid().getStorageService().getCachedInventory()
							.get(AEItemKey.of(Items.IRON_INGOT));
					check(helper, iron == 16, "sleeping storage bus did not wake on chest placement: " + iron);
				})
				.thenSucceed();
	}

	/**
	 * Large-network checks: map collector skips plain cables when no intruder is present, RingService
	 * deduplicates identical map payloads, Holo Terminal picks top 6 cleanly, Watchdog reuses IDLE
	 * singleton, and offline Charging Pylon does zero entity queries.
	 */
	static void mapHoloPylonWatchdogPerf(GameTestHelper helper) {
		ServerPlayer owner = SecurityNetwork.player(helper, "ScaleOwner");
		helper.setBlock(new BlockPos(0, 1, 0), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 0), AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 0)))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(new BlockPos(2, 1, 0), SecurityContent.block.get());
		SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(2, 1, 0)));
		station.placedBy(owner);
		BlockPos wapPos = new BlockPos(3, 1, 0);
		helper.setBlock(wapPos, AEBlocks.WIRELESS_ACCESS_POINT.block());
		BlockPos holoPos = new BlockPos(4, 1, 0);
		helper.setBlock(holoPos, HoloContent.block.get());

		// 40 plain glass cables forming a 5x2x4 connected mesh behind the row.
		for (int x = 0; x < 5; x++) {
			for (int z = 1; z <= 4; z++) {
				for (int y = 1; y <= 2; y++) {
					PartHelper.setPart(helper.getLevel(), helper.absolutePos(new BlockPos(x, y, z)), null, null,
							AEParts.GLASS_CABLE.item(AEColor.ORANGE));
				}
			}
		}
		@SuppressWarnings("unchecked")
		CraftingWatchdogPart watchdog = PartHelper.setPart(helper.getLevel(),
				helper.absolutePos(new BlockPos(4, 2, 4)), Direction.UP, null,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		check(helper, watchdog != null, "watchdog not placed");

		// Separate offline Charging Pylon (not attached to any network).
		BlockPos offlinePylonPos = new BlockPos(0, 1, 6);
		helper.setBlock(offlinePylonPos, PylonContent.block.get());

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = station.node().getGrid();
					check(helper, grid != null && station.node().isActive(), "network not active");
					var storage = grid.getStorageService().getInventory();
					// Insert 15 distinct items with counts 10, 20, ..., 150 (top 6 are indices 14..9).
					for (int i = 0; i < FIFTEEN_ITEMS.length; i++) {
						storage.insert(AEItemKey.of(FIFTEEN_ITEMS[i]), (i + 1) * 10L, Actionable.MODULATE,
								IActionSource.empty());
					}

					// 1. NetworkMapCollector skips 40 cable nodes when no untrusted player is in the level.
					ItemStack ring = new ItemStack(RingContent.ring.get());
					((MeRingItem) ring.getItem()).injectAEPower(ring, 100_000, Actionable.MODULATE);
					ring.set(AEComponents.WIRELESS_LINK_TARGET,
							GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(wapPos)));
					BlockPos near = helper.absolutePos(wapPos);
					owner.setPos(near.getX(), near.getY(), near.getZ());

					NetworkMapPayload map = NetworkMapCollector.collect(owner, grid, ring);
					check(helper, map.active() && map.markers().stream().anyMatch(m -> m.kind() == NetworkMarkerKind.DRIVE),
							"missing drive marker");
					check(helper, NetworkMapCollector.lastScannedNodes() <= 5,
							"NetworkMapCollector walked " + NetworkMapCollector.lastScannedNodes()
									+ " nodes with no intruders present");

					// 2. RingService deduplicates identical NetworkMapPayload emissions.
					RingService.forget(owner);
					RingContent.slot.set(owner, ring);
					long sentBefore = RingService.mapPacketsSent();
					RingService.update(owner);
					RingService.update(owner);
					long sentDelta = RingService.mapPacketsSent() - sentBefore;
					check(helper, sentDelta == 1,
							"RingService sent " + sentDelta + " identical map payloads across 2 idle updates");
					RingContent.slot.set(owner, ItemStack.EMPTY);
					RingService.forget(owner);

					// 4. Idle CraftingWatchdog reuses WatchdogReport.IDLE without per-tick allocation.
					watchdog.tickingRequest(watchdog.getMainNode().getNode(), 20);
					check(helper, watchdog.report() == WatchdogReport.IDLE,
							"idle CraftingWatchdog allocated a fresh WatchdogReport instead of reusing IDLE");

					// 5. Offline ChargingPylon does zero level entity queries.
					ChargingPylonBlockEntity offline = ChargingPylonBlockEntity.class.cast(helper.getBlockEntity(offlinePylonPos));
					check(helper, !offline.node().isActive(), "offline pylon unexpectedly active");
					long queriesBefore = ChargingPylonBlockEntity.entityQueryCount();
					for (int i = 0; i < 10; i++) {
						offline.chargeNearby(10);
					}
					check(helper, ChargingPylonBlockEntity.entityQueryCount() == queriesBefore,
							"offline ChargingPylon ran "
									+ (ChargingPylonBlockEntity.entityQueryCount() - queriesBefore)
									+ " entity queries");
				})
				.thenIdle(25)
				.thenExecute(() -> {
					// 3. Holo Terminal selects exact top 6 items descending.
					HoloTerminalBlockEntity holo = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holoPos));
					check(helper, holo.totalTypes() == FIFTEEN_ITEMS.length,
							"expected 15 types, got " + holo.totalTypes());
					List<AEItemKey> expected = List.of(
							AEItemKey.of(FIFTEEN_ITEMS[14]), AEItemKey.of(FIFTEEN_ITEMS[13]),
							AEItemKey.of(FIFTEEN_ITEMS[12]), AEItemKey.of(FIFTEEN_ITEMS[11]),
							AEItemKey.of(FIFTEEN_ITEMS[10]), AEItemKey.of(FIFTEEN_ITEMS[9]));
					check(helper, holo.preview().equals(expected),
							"holo preview mismatch: " + holo.preview());
				})
				.thenSucceed();
	}
}
