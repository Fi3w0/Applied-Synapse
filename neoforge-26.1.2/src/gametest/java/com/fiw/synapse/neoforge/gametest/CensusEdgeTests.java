package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Future;

import com.fiw.synapse.census.CensusCollector;
import com.fiw.synapse.census.CensusCommand;
import com.fiw.synapse.core.census.CensusReport;
import com.fiw.synapse.core.census.CensusSort;
import com.fiw.synapse.core.census.NetworkEntry;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.features.IPlayerRegistry;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.me.Grid;
import appeng.me.service.TickManagerService;

/** Edge-case game tests for the {@code /synapse census} command on empty and very large grids. */
final class CensusEdgeTests {
	/** Destroyed/empty grids are skipped, minimal unpowered grids report zeros, invalid args fail. */
	static void emptyGridsAndInvalidArgs(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos doomed = helper.absolutePos(new BlockPos(0, 1, 1));
		BlockPos lone = helper.absolutePos(new BlockPos(3, 1, 1));
		PartHelper.setPart(level, doomed, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		PartHelper.setPart(level, lone, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		int[] doomedSerial = new int[1];

		helper.startSequence()
				.thenIdle(10)
				.thenExecute(() -> {
					var cable = PartHelper.getPart(level, doomed, null);
					check(helper, cable != null && cable.getGridNode() != null, "doomed cable has no node");
					doomedSerial[0] = ((Grid) cable.getGridNode().getGrid()).getSerialNumber();
					level.destroyBlock(doomed, false);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					var loneCable = PartHelper.getPart(level, lone, null);
					check(helper, loneCable != null && loneCable.getGridNode() != null, "lone cable has no node");
					int loneSerial = ((Grid) loneCable.getGridNode().getGrid()).getSerialNumber();

					// Every network, not the top 100: the other game tests' networks are alive too.
					List<NetworkEntry> all = CensusCollector.entries(level.getServer());
					boolean hasDoomed = all.stream().anyMatch(e -> e.serial() == doomedSerial[0]);
					check(helper, !hasDoomed, "destroyed/empty grid #" + doomedSerial[0] + " still in census");

					NetworkEntry minimal = all.stream()
							.filter(e -> e.serial() == loneSerial)
							.findFirst()
							.orElse(null);
					check(helper, minimal != null, "minimal grid #" + loneSerial + " missing from census");
					check(helper, minimal.nodes() == 1, "expected 1 node, got " + minimal.nodes());
					check(helper, minimal.itemTypes() == 0, "expected 0 item types, got " + minimal.itemTypes());
					check(helper, minimal.cpus() == 0 && minimal.busyCpus() == 0, "expected 0 CPUs");
					check(helper, NetworkEntry.UNKNOWN_OWNER.equals(minimal.owner()),
							"expected unowned, got " + minimal.owner());
					check(helper, minimal.busiestDevices().isEmpty(),
							"expected no busiest devices, got " + minimal.busiestDevices());

					// Empty report formatting check.
					CensusReport empty = CensusReport.build(List.of(), CensusSort.SIZE, 10, false);
					List<Component> emptyLines = CensusCommand.formatReport(empty);
					check(helper, emptyLines.size() == 1 && emptyLines.getFirst().getString().contains("No active"),
							"unexpected empty report output: " + emptyLines);

					// Invalid arguments must be rejected by Brigadier.
					CommandSourceStack admin = TestCommands.operator(level,
							new ArrayList<>());
					for (String bad : List.of("synapse census 0", "synapse census -5",
							"synapse census 101", "synapse census bogus", "synapse census busy 0")) {
						boolean rejected = false;
						try {
							level.getServer().getCommands().getDispatcher().execute(bad, admin);
						} catch (CommandSyntaxException expected) {
							rejected = true;
						}
						check(helper, rejected, "invalid command was accepted: " + bad);
					}
					level.destroyBlock(lone, false);
				})
				.thenSucceed();
	}

	/** Large multi-chunk grid with 200+ nodes, 50+ item types, 2 CPUs (1 busy), multiple tickables & timing on. */
	static void largeMultiChunkGrid(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		List<BlockPos> placed = new ArrayList<>();
		// Uncached offline UUID: must resolve to 8-char prefix without hanging.
		UUID offlineUuid = UUID.randomUUID();
		String expectedPrefix = offlineUuid.toString().substring(0, 8);
		int ownerId = IPlayerRegistry.getMapping(level.getServer())
				.getPlayerId(new GameProfile(offlineUuid, "UncachedOffline"));

		placeBlock(helper, placed, new BlockPos(0, 1, 0), AEBlocks.CREATIVE_ENERGY_CELL.block());
		placeBlock(helper, placed, new BlockPos(1, 1, 0), AEBlocks.CONTROLLER.block());

		// Two drives with 5x 64k cells each so we can store 60+ distinct item types.
		BlockPos drive1Pos = new BlockPos(2, 1, 0);
		BlockPos drive2Pos = new BlockPos(3, 1, 0);
		placeBlock(helper, placed, drive1Pos, AEBlocks.DRIVE.block());
		placeBlock(helper, placed, drive2Pos, AEBlocks.DRIVE.block());
		DriveBlockEntity drive1 = helper.getBlockEntity(drive1Pos, DriveBlockEntity.class);
		DriveBlockEntity drive2 = helper.getBlockEntity(drive2Pos, DriveBlockEntity.class);
		for (int slot = 0; slot < 5; slot++) {
			drive1.getInternalInventory().setItemDirect(slot, AEItems.ITEM_CELL_64K.stack());
			drive2.getInternalInventory().setItemDirect(slot, AEItems.ITEM_CELL_64K.stack());
		}
		drive1.getMainNode().setOwningPlayerId(ownerId);
		drive2.getMainNode().setOwningPlayerId(ownerId);

		// Two separate 1-block crafting CPUs (kept inside the 5x5 plot footprint).
		placeBlock(helper, placed, new BlockPos(4, 1, 0), AEBlocks.CRAFTING_STORAGE_64K.block());
		placeBlock(helper, placed, new BlockPos(0, 1, 2), AEBlocks.CRAFTING_STORAGE_64K.block());
		placeCable(level, placed, helper.absolutePos(new BlockPos(0, 1, 1)));

		// Pattern provider + blocked chest to keep 1 CPU busy.
		BlockPos providerPos = new BlockPos(4, 1, 1);
		placeBlock(helper, placed, providerPos, AEBlocks.PATTERN_PROVIDER.block());
		placeBlock(helper, placed, providerPos.above(), Blocks.CHEST);
		helper.getBlockEntity(providerPos, PatternProviderBlockEntity.class).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(
						List.of(new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1)),
						List.of(new GenericStack(AEItemKey.of(Items.STONE), 1))));

		// Ticking devices: Stock Keeper + Crafting Watchdog.
		BlockPos keeperPos = new BlockPos(1, 1, 1);
		placeBlock(helper, placed, keeperPos, StockContent.block.get());
		StockKeeperBlockEntity keeper = helper.getBlockEntity(keeperPos, StockKeeperBlockEntity.class);
		keeper.node().setOwningPlayerId(ownerId);

		BlockPos watchdogCable = helper.absolutePos(new BlockPos(2, 1, 1));
		placeCable(level, placed, watchdogCable);
		@SuppressWarnings("unchecked")
		CraftingWatchdogPart watchdog = PartHelper.setPart(level, watchdogCable, Direction.NORTH, null,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		check(helper, watchdog != null, "watchdog not placed");

		// 200+ cable nodes stacked vertically inside a 4x4 footprint so nothing spills into sibling plots.
		for (int y = 2; y < 16; y++) {
			for (int x = 0; x < 4; x++) {
				for (int z = 1; z <= 4; z++) {
					placeCable(level, placed, helper.absolutePos(new BlockPos(x, y, z)));
				}
			}
		}

		// High-altitude bridge (y=20) to cross into an adjacent chunk without touching any ground plot.
		// Blue, so it never joins the red cable column of the anchor edge test in a sibling plot.
		BlockPos towerBase = helper.absolutePos(new BlockPos(0, 16, 1));
		for (int dy = 0; dy <= 4; dy++) {
			placeCable(level, placed, towerBase.above(dy), AEColor.BLUE);
		}
		BlockPos highStart = towerBase.above(4);
		net.minecraft.world.level.ChunkPos startChunk = net.minecraft.world.level.ChunkPos.containing(highStart);
		for (int step = 1; step <= 16; step++) {
			BlockPos p = highStart.east(step);
			placeCable(level, placed, p, AEColor.BLUE);
			if (!net.minecraft.world.level.ChunkPos.containing(p).equals(startChunk)) {
				break;
			}
		}

		Future<?>[] planFuture = new Future<?>[1];
		boolean[] prevMonitoring = new boolean[1];

		helper.startSequence()
				.thenIdle(70)
				.thenExecute(() -> {
					IGrid rawGrid = keeper.node().getGrid();
					check(helper, rawGrid instanceof Grid && keeper.node().isActive(), "large grid not active");
					var inv = rawGrid.getStorageService().getInventory();
					IActionSource src = IActionSource.ofMachine(keeper);
					int inserted = 0;
					for (Item item : BuiltInRegistries.ITEM) {
						if (item == Items.AIR) {
							continue;
						}
						long added = inv.insert(AEItemKey.of(item), 1, Actionable.MODULATE, src);
						if (added > 0 && ++inserted >= 60) {
							break;
						}
					}
					inv.insert(AEItemKey.of(Items.COBBLESTONE), 4, Actionable.MODULATE, src);
					check(helper, inserted >= 50, "only inserted " + inserted + " item types");
					planFuture[0] = rawGrid.getCraftingService().beginCraftingCalculation(
							level, () -> src, AEItemKey.of(Items.STONE), 1,
							CalculationStrategy.REPORT_MISSING_ITEMS);
				})
				.thenWaitUntil(() -> check(helper, planFuture[0].isDone(), "planning large grid job"))
				.thenExecute(() -> {
					ICraftingPlan plan = (ICraftingPlan) planFuture[0].resultNow();
					var res = keeper.node().getGrid().getCraftingService()
							.submitJob(plan, null, null, false, IActionSource.ofMachine(keeper));
					check(helper, res.successful(), "large grid job failed: " + res.errorCode());
					prevMonitoring[0] = TickManagerService.MONITORING_ENABLED;
					TickManagerService.MONITORING_ENABLED = true;
				})
				.thenIdle(25)
				.thenExecute(() -> {
					try {
						Grid grid = (Grid) keeper.node().getGrid();
						int serial = grid.getSerialNumber();

						for (CensusSort sort : CensusSort.values()) {
							CensusReport report = CensusCollector.collect(level.getServer(), sort, 100);
							NetworkEntry match = report.entries().stream()
									.filter(e -> e.serial() == serial)
									.findFirst()
									.orElse(null);
							check(helper, match != null, "large grid missing under sort " + sort);
							check(helper, match.nodes() >= 200, "expected >= 200 nodes, got " + match.nodes());
							check(helper, match.chunks() >= 2, "expected >= 2 chunks, got " + match.chunks());
							check(helper, match.itemTypes() >= 50,
									"expected >= 50 item types, got " + match.itemTypes());
							check(helper, match.cpus() >= 2, "expected >= 2 CPUs, got " + match.cpus());
							check(helper, match.busyCpus() >= 1,
									"expected >= 1 busy CPU, got " + match.busyCpus());
							check(helper, match.busiestDevices().size() <= NetworkEntry.MAX_BUSIEST_DEVICES,
									"busiest cap exceeded: " + match.busiestDevices().size());
							check(helper, expectedPrefix.equals(match.owner()),
									"uncached offline owner mismatch: expected " + expectedPrefix
											+ ", got " + match.owner());
						}

						// Execute all command variants through Brigadier with monitoring enabled.
						for (String cmd : List.of("synapse census", "synapse census size 100",
								"synapse census types 5", "synapse census cpus 5", "synapse census busy 5")) {
							List<Component> out = new ArrayList<>();
							CommandSourceStack admin = TestCommands.operator(level, out);
							int count = level.getServer().getCommands().getDispatcher().execute(cmd, admin);
							check(helper, count >= 1, cmd + " returned " + count);
							check(helper, out.stream().anyMatch(c -> c.getString().contains("ME Network Census")),
									cmd + " missing header");
						}
					} catch (CommandSyntaxException ex) {
						throw new AssertionError(ex);
					} finally {
						TickManagerService.MONITORING_ENABLED = prevMonitoring[0];
						for (BlockPos pos : placed) {
							level.destroyBlock(pos, false);
						}
					}
				})
				.thenSucceed();
	}

	private static void placeBlock(GameTestHelper helper, List<BlockPos> placed, BlockPos rel,
			net.minecraft.world.level.block.Block block) {
		helper.setBlock(rel, block);
		placed.add(helper.absolutePos(rel));
	}

	private static void placeCable(ServerLevel level, List<BlockPos> placed, BlockPos abs) {
		placeCable(level, placed, abs, AEColor.TRANSPARENT);
	}

	private static void placeCable(ServerLevel level, List<BlockPos> placed, BlockPos abs, AEColor color) {
		PartHelper.setPart(level, abs, null, null, AEParts.GLASS_CABLE.item(color));
		placed.add(abs);
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private CensusEdgeTests() {
	}
}
