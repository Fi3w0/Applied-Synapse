package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.scanner.BusChecks;
import com.fiw.synapse.scanner.ProblemCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.automation.ImportBusPart;

/** Hardening round 22: large-network and multi-part scaling for scanner, ring map and Holo Terminals. */
final class HardeningRound22ScaleTests {
	private static final int BOOT_TICKS = 50;
	private static final Item[] TEN_ITEMS = {
			Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.COAL, Items.DIAMOND,
			Items.EMERALD, Items.REDSTONE, Items.LAPIS_LAZULI, Items.QUARTZ, Items.AMETHYST_SHARD
	};

	private HardeningRound22ScaleTests() {
	}

	/**
	 * Multiple staggered ring wearers on the same network share one recent ProblemCollector scan,
	 * a ring without HUD when NETWORK_MAP is off skips problem/device scans, and AE2 Import Buses
	 * facing empty chests do not build IPartitionList filters during scans.
	 */
	static void scannerAndRingScale(GameTestHelper helper) {
		BlockPos ctrlPos = new BlockPos(3, 1, 2);
		BlockPos cellPos = new BlockPos(3, 2, 2);
		BlockPos wap1Pos = new BlockPos(4, 1, 2);
		BlockPos wap2Pos = new BlockPos(2, 1, 2);
		helper.setBlock(ctrlPos, AEBlocks.CONTROLLER.block());
		helper.setBlock(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(wap1Pos, AEBlocks.WIRELESS_ACCESS_POINT.block());
		helper.setBlock(wap2Pos, AEBlocks.WIRELESS_ACCESS_POINT.block());

		// 12 AE2 Import Buses on two separate 6-channel colored glass-cable branches off the controller.
		for (int i = 0; i < 6; i++) {
			placeFilteredImportBus(helper, new BlockPos(i, 1, 3), AEColor.PURPLE);
			placeFilteredImportBus(helper, new BlockPos(i, 1, 1), AEColor.ORANGE);
		}
		BlockPos testChestPos = new BlockPos(3, 2, 3);

		ServerPlayer p1 = SecurityNetwork.player(helper, "RingScaleOne");
		ServerPlayer p2 = SecurityNetwork.player(helper, "RingScaleTwo");
		BlockPos near = helper.absolutePos(wap1Pos);
		p1.setPos(near.getX(), near.getY(), near.getZ());
		p2.setPos(near.getX(), near.getY(), near.getZ());

		ItemStack ring1 = linkedRing(helper, wap1Pos, true);
		ItemStack ring2 = linkedRing(helper, wap2Pos, true);
		ItemStack bareRing = linkedRing(helper, wap1Pos, false);

		long[] scansAfterP1 = new long[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var wap1 = WirelessAccessPointBlockEntity.class.cast(helper.getBlockEntity(wap1Pos));
					IGrid grid = wap1.getGrid();
					check(helper, grid != null && wap1.isActive(), "wireless network not active");

					// Part A: Empty-chest AE2 Import Buses build 0 IPartitionLists during ProblemCollector.scan.
					long buildsBefore = BusChecks.partitionBuildCount();
					GridLink link1 = new GridLink(helper.getLevel().dimension(), helper.absolutePos(wap1Pos));
					ProblemCollector.scan(helper.getLevel().getServer(), link1, grid, ScannerSettings.DEFAULTS);
					check(helper, BusChecks.partitionBuildCount() == buildsBefore,
							"empty-chest AE2 Import Buses built "
									+ (BusChecks.partitionBuildCount() - buildsBefore) + " IPartitionLists");

					// Put an item in one chest with no drive -> must still build filter once & detect refusal.
					ChestBlockEntity.class.cast(helper.getBlockEntity(testChestPos))
							.setItem(0, new ItemStack(Items.GOLD_INGOT, 4));
				})
				.thenIdle(2)
				.thenExecute(() -> {
					var wap1 = WirelessAccessPointBlockEntity.class.cast(helper.getBlockEntity(wap1Pos));
					IGrid grid = wap1.getGrid();
					GridLink link1 = new GridLink(helper.getLevel().dimension(), helper.absolutePos(wap1Pos));
					long buildsBefore = BusChecks.partitionBuildCount();
					ProblemCollector.scan(helper.getLevel().getServer(), link1, grid, ScannerSettings.DEFAULTS);
					check(helper, BusChecks.partitionBuildCount() == buildsBefore + 1,
							"expected exactly 1 partition build for the 1 non-empty bus, got "
									+ (BusChecks.partitionBuildCount() - buildsBefore));

					// Clear chest before ring scaling test.
					ChestBlockEntity.class.cast(helper.getBlockEntity(testChestPos)).setItem(0, ItemStack.EMPTY);
				})
				.thenIdle(25)
				.thenExecute(() -> {
					var wap1 = WirelessAccessPointBlockEntity.class.cast(helper.getBlockEntity(wap1Pos));
					IGrid grid = wap1.getGrid();
					// Part B: Two staggered ring wearers linked to different WAPs on the same grid share 1 scan.
					long before = ProblemCollector.fullScanCount(grid);
					RingContent.slot.set(p1, ring1);
					RingService.update(p1);
					scansAfterP1[0] = ProblemCollector.fullScanCount(grid);
					check(helper, scansAfterP1[0] == before + 1,
							"first ring update should run 1 scan, ran " + (scansAfterP1[0] - before));
				})
				.thenIdle(5)
				.thenExecute(() -> {
					var wap1 = WirelessAccessPointBlockEntity.class.cast(helper.getBlockEntity(wap1Pos));
					IGrid grid = wap1.getGrid();
					RingContent.slot.set(p2, ring2);
					RingService.update(p2);
					long delta = ProblemCollector.fullScanCount(grid) - scansAfterP1[0];
					check(helper, delta == 0,
							"second staggered ring wearer ran " + delta + " redundant full scans within scanTicks");

					// Part C: Ring without HUD when NETWORK_MAP is disabled runs 0 scans and 0 node walks.
					try {
						FeatureToggleManager.setEnabled("network_map", false);
						long beforeScans = ProblemCollector.fullScanCount(grid);
						RingContent.slot.set(p1, bareRing);
						RingService.update(p1);
						check(helper, ProblemCollector.fullScanCount(grid) == beforeScans,
								"bare ring with network_map off still ran ProblemCollector.scan");
						check(helper, NetworkMapCollector.lastScannedNodes() == 0,
								"bare ring with network_map off still walked "
										+ NetworkMapCollector.lastScannedNodes() + " grid nodes");
					} finally {
						FeatureToggleManager.setEnabled("network_map", true);
						RingContent.slot.set(p1, ItemStack.EMPTY);
						RingContent.slot.set(p2, ItemStack.EMPTY);
						RingService.forget(p1);
						RingService.forget(p2);
					}
				})
				.thenSucceed();
	}

	private static void placeFilteredImportBus(GameTestHelper helper, BlockPos cablePos, AEColor color) {
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), null, null,
				AEParts.GLASS_CABLE.item(color));
		helper.setBlock(cablePos.above(), Blocks.CHEST);
		ImportBusPart bus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos),
				Direction.UP, null, AEParts.IMPORT_BUS.get());
		check(helper, bus != null, "import bus at " + cablePos + " not placed");
		bus.getConfig().addFilter(AEItemKey.of(Items.GOLD_INGOT));
	}

	/**
	 * Six Holo Terminals on the same network must share one cached top-6 inventory scan per 20-tick
	 * interval instead of scanning the entire network storage six times per second.
	 */
	static void holoTerminalsShareGridPreview(GameTestHelper helper) {
		BlockPos cellPos = new BlockPos(0, 1, 1);
		BlockPos drivePos = new BlockPos(1, 1, 1);
		helper.setBlock(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(drivePos, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());

		BlockPos[] holos = {
				new BlockPos(2, 1, 1), new BlockPos(3, 1, 1), new BlockPos(4, 1, 1),
				new BlockPos(2, 1, 2), new BlockPos(3, 1, 2), new BlockPos(4, 1, 2)
		};
		for (BlockPos p : holos) {
			helper.setBlock(p, HoloContent.block.get());
		}
		long[] scansBefore = new long[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					HoloTerminalBlockEntity first = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holos[0]));
					check(helper, first.node().isActive(), "holo terminal not active");
					var storage = first.node().getGrid().getStorageService().getInventory();
					for (int i = 0; i < TEN_ITEMS.length; i++) {
						storage.insert(AEItemKey.of(TEN_ITEMS[i]), (i + 1) * 10L, Actionable.MODULATE,
								IActionSource.empty());
					}
				})
				.thenIdle(25)
				.thenExecute(() -> {
					IGrid grid = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holos[0])).node().getGrid();
					scansBefore[0] = HoloTerminalBlockEntity.previewScanCount(grid);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					IGrid grid = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holos[0])).node().getGrid();
					long delta = HoloTerminalBlockEntity.previewScanCount(grid) - scansBefore[0];
					List<AEItemKey> expected = List.of(
							AEItemKey.of(TEN_ITEMS[9]), AEItemKey.of(TEN_ITEMS[8]), AEItemKey.of(TEN_ITEMS[7]),
							AEItemKey.of(TEN_ITEMS[6]), AEItemKey.of(TEN_ITEMS[5]), AEItemKey.of(TEN_ITEMS[4]));
					for (BlockPos p : holos) {
						HoloTerminalBlockEntity holo = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(p));
						check(helper, holo.totalTypes() == TEN_ITEMS.length && holo.preview().equals(expected),
								"holo terminal at " + p + " preview mismatch: " + holo.preview());
					}
					// 40 ticks = 2 intervals -> sharing across 6 terminals should do at most 3 scans (not 12).
					check(helper, delta <= 3,
							"6 Holo Terminals ran " + delta + " full inventory scans in 40 ticks (expected <= 3)");
				})
				.thenSucceed();
	}

	private static ItemStack linkedRing(GameTestHelper helper, BlockPos wapPos, boolean withHud) {
		ItemStack ring = new ItemStack(RingContent.ring.get());
		((MeRingItem) ring.getItem()).injectAEPower(ring, 100_000, Actionable.MODULATE);
		ring.set(AEComponents.WIRELESS_LINK_TARGET,
				GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(wapPos)));
		if (withHud) {
			MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(RingCard.HUD)));
		}
		return ring;
	}
}
