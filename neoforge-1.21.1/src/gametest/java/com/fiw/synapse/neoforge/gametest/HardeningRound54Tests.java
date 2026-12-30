package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.scanner.ProblemCollector;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;

import net.neoforged.neoforge.common.util.FakePlayerFactory;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.AEKeyFilter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.AEBasePart;

/** Hardening round 54: what grows with the number of patterns, buses and wearers on a network. */
final class HardeningRound54Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final IActionSource NOBODY = IActionSource.empty();
	private static final int LOOKS = 20;
	/** Reports a bus on the first look. */
	private static final ScannerSettings AT_ONCE = new ScannerSettings(ScannerSettings.DEFAULT_SCAN_TICKS,
			ScannerSettings.DEFAULT_RANGE, ScannerSettings.DEFAULT_MAX_OUTLINES, 0,
			ScannerSettings.DEFAULT_ENERGY_PER_SCAN, ScannerSettings.DEFAULT_CAPACITY,
			ScannerSettings.DEFAULT_MEMORY_LIMIT, true);

	/**
	 * Each open terminal asks for the craftables on every tick. With the Stock Keeper switched off that must
	 * not look up every pattern of the network, only leave out what a keeper alone could unpack.
	 */
	static void craftablesWithTheKeeperOff(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos at = RingRig.DRIVE.east();
		helper.setBlock(at, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(at));
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					List<AEItemKey> made = new ArrayList<>(HardeningPerfScaleTests.manyKeys(500));
					made.add(GOLD);
					patterns(helper, rig.grid(), made);
					keeper.setRuleItem(0, IRON);
					keeper.setRuleItem(1, GOLD);
					var crafting = rig.grid().getCraftingService();
					check(helper, crafting.getCraftables(AEKeyFilter.none()).contains(IRON), "the keeper offers no iron");
					long usual = PerfMeter.bytes(() -> crafting.getCraftables(AEKeyFilter.none()));
					SwitchedOff.during("me_stock_keeper", () -> {
						Set<AEKey> listed = crafting.getCraftables(AEKeyFilter.none());
						check(helper, !listed.contains(IRON), "iron is listed, but only the keeper could make it");
						check(helper, listed.containsAll(made), "an item with a pattern of its own is not listed");
						long bytes = PerfMeter.bytes(() -> crafting.getCraftables(AEKeyFilter.none()));
						check(helper, bytes < 2 * usual, "the list allocates " + bytes + " bytes with the keeper off, "
								+ usual + " with it on");
					});
				})
				.thenSucceed();
	}

	private static void patterns(GameTestHelper helper, IGrid grid, List<AEItemKey> made) {
		List<IPatternDetails> patterns = made.stream()
				.map(key -> PatternDetailsHelper.decodePattern(PatternDetailsHelper.encodeProcessingPattern(
						List.of(new GenericStack(AEItemKey.of(Items.STONE), 1)), List.of(new GenericStack(key, 1))),
						helper.getLevel()))
				.toList();
		grid.getCraftingService().addGlobalCraftingProvider(new ICraftingProvider() {
			@Override
			public List<IPatternDetails> getAvailablePatterns() {
				return patterns;
			}

			@Override
			public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs) {
				return false;
			}

			@Override
			public boolean isBusy() {
				return true;
			}
		});
	}

	/** Import buses in front of a full network, with the same items waiting: each item is offered once in a look. */
	static void stuckBusesShareTheAnswers(GameTestHelper helper) {
		AEBasePart first = BusNetwork.build(helper, AEParts.IMPORT_BUS.get());
		cells(helper).setItemDirect(0, ItemStack.EMPTY);
		List<Direction> sides = List.of(Direction.EAST, Direction.NORTH, Direction.SOUTH, Direction.UP);
		for (Direction side : sides) {
			BlockPos chest = BusNetwork.BUS.relative(side);
			if (side != Direction.EAST) {
				helper.setBlock(chest, Blocks.CHEST);
				PartHelper.setPart(helper.getLevel(), helper.absolutePos(BusNetwork.BUS), side, null,
						AEParts.IMPORT_BUS.get());
			}
			var slots = BaseContainerBlockEntity.class.cast(helper.getBlockEntity(chest));
			for (int slot = 0; slot < slots.getContainerSize(); slot++) {
				slots.setItem(slot, new ItemStack(BuiltInRegistries.ITEM.byId(100 + slot)));
			}
		}
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					int kinds = BusNetwork.chest(helper).getContainerSize();
					Sink full = Sink.on(BusNetwork.grid(helper, first), 0);
					// Equal problems of one block are one problem.
					check(helper, stuck(helper, first) == 1, "the buses are not reported");
					check(helper, full.asked >= kinds && full.asked <= 2 * kinds, "the network was offered " + full.asked
							+ " stacks for " + kinds + " kinds of items");
				})
				.thenSucceed();
	}

	/** A Rule Import Bus with a priority bound uses a part of the network, so the answer for all of it is not its own. */
	static void boundedBusAsksItsOwnPart(GameTestHelper helper) {
		AEBasePart whole = BusNetwork.build(helper, AEParts.IMPORT_BUS.get());
		BlockPos north = BusNetwork.BUS.north();
		helper.setBlock(north, Blocks.CHEST);
		RuleImportBusPart bounded = PartHelper.setPart(helper.getLevel(), helper.absolutePos(BusNetwork.BUS),
				Direction.NORTH, null, BusContent.importBus.get());
		bounded.getUpgrades().addItems(BusNetwork.filterCard(true));
		bounded.setPriority(5);
		bounded.setBoundEnabled(true);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT));
					BaseContainerBlockEntity.class.cast(helper.getBlockEntity(north)).setItem(0, new ItemStack(Items.IRON_INGOT));
					check(helper, bounded.refusedByNetwork() != null, "storage at priority 0 took it past the bound");
					check(helper, stuck(helper, whole) == 1, stuck(helper, whole) + " buses are reported, not the bounded one");
				})
				.thenSucceed();
	}

	private static long stuck(GameTestHelper helper, AEBasePart bus) {
		GridLink link = new GridLink(helper.getLevel().dimension(), helper.absolutePos(BusNetwork.BUS));
		return ProblemCollector.scan(helper.getLevel().getServer(), link, BusNetwork.grid(helper, bus), AT_ONCE)
				.problems().stream().filter(problem -> problem.box().kind() == ProblemKind.BUS_STUCK)
				.map(problem -> problem.device().getString() + problem.detail().getString()).count();
	}

	/**
	 * Below N a regulated bus on an ME Interface has to know what the other network lists but does not give
	 * out. Many inserts in a tick must not list all of that network each time, and still end at exactly N.
	 */
	static void fillingRegulatedBusListsOnceATick(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		MEStorage[] view = regulatedNetwork(helper, bus, 100, true);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenWaitUntil(() -> mounted(helper, bus, view))
				.thenExecute(() -> {
					IGrid far = far(helper);
					ListedStorage.mount(far, IRON, 6);
					Listings listings = Listings.on(far);
					for (int i = 0; i < LOOKS; i++) {
						check(helper, view[0].insert(IRON, 2, Actionable.SIMULATE, NOBODY) == 2, "no room below N");
						check(helper, view[0].insert(IRON, 2, Actionable.MODULATE, NOBODY) == 2, "no room below N");
					}
					check(helper, listings.count <= 2, "the far network was listed " + listings.count + " times for "
							+ 2 * LOOKS + " inserts in a tick");
					MEStorage there = far.getStorageService().getInventory();
					there.extract(IRON, 10, Actionable.MODULATE, NOBODY);
					there.insert(IRON, 4, Actionable.MODULATE, NOBODY);
					long room = view[0].insert(IRON, 500, Actionable.MODULATE, NOBODY);
					check(helper, room == 60, "34 and 6 that cannot be taken out leave room for 60, not " + room);
					check(helper, view[0].insert(IRON, 500, Actionable.MODULATE, NOBODY) == 0, "more than N went in");
				})
				.thenSucceed();
	}

	/** What the bus itself puts where nothing comes out again counts at once, not from the next tick on. */
	static void regulatedSinkStopsAtN(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		MEStorage[] view = regulatedNetwork(helper, bus, 100, false);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenWaitUntil(() -> mounted(helper, bus, view))
				.thenExecute(() -> {
					Sink sink = Sink.on(far(helper), Long.MAX_VALUE);
					for (int i = 0; i < LOOKS; i++) {
						view[0].insert(IRON, 8, Actionable.MODULATE, NOBODY);
					}
					check(helper, sink.held.get(IRON) == 100, sink.held.get(IRON) + " went in, not 100");
				})
				.thenSucceed();
	}

	/** A Rule Storage Bus with N on an ME Interface of another network, with or without a cell. */
	private static MEStorage[] regulatedNetwork(GameTestHelper helper, RuleStorageBusPart bus, int limit, boolean cell) {
		helper.setBlock(BusNetwork.CHEST, AEBlocks.INTERFACE.block());
		BlockPos drive = BusNetwork.CHEST.east();
		helper.setBlock(drive, AEBlocks.DRIVE.block());
		if (cell) {
			DriveBlockEntity.class.cast(helper.getBlockEntity(drive)).getInternalInventory()
					.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		}
		helper.setBlock(drive.east(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
		bus.getUpgrades().addItems(RegulatorTests.regulator(limit));
		return new MEStorage[1];
	}

	private static void mounted(GameTestHelper helper, RuleStorageBusPart bus, MEStorage[] view) {
		bus.mountInventories((storage, priority) -> view[0] = storage);
		check(helper, view[0] != null, "the bus did not find the network");
	}

	private static IGrid far(GameTestHelper helper) {
		return InterfaceBlockEntity.class.cast(helper.getBlockEntity(BusNetwork.CHEST)).getMainNode().getGrid();
	}

	/** Wearers of one network in two dimensions take turns, and each finds what the last one there looked up. */
	static void wearersInTwoDimensions(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					var here = SecurityNetwork.player(helper, "Here54");
					var nether = FakePlayerFactory.get(helper.getLevel().getServer().getLevel(Level.NETHER),
							new GameProfile(UUID.randomUUID(), "There54"));
					ItemStack ring = rig.ring();
					int nodes = 0;
					for (int i = 0; i < LOOKS; i++) {
						var home = NetworkMapCollector.collect(here, rig.grid(), ring, false, 10);
						nodes += NetworkMapCollector.lastScannedNodes();
						var away = NetworkMapCollector.collect(nether, rig.grid(), ring, false, 10);
						nodes += NetworkMapCollector.lastScannedNodes();
						check(helper, !home.markers().isEmpty() && away.markers().isEmpty(),
								"a wearer got the map of the other dimension");
					}
					check(helper, nodes == 2, "the one drive was looked at " + nodes + " times for " + LOOKS
							+ " looks from each of two dimensions");
				})
				.thenSucceed();
	}

	private static InternalInventory cells(GameTestHelper helper) {
		return DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1))).getInternalInventory();
	}

	/** Storage that takes up to an amount of each item, lists it and gives nothing out. Counts how often it is asked. */
	private static final class Sink implements MEStorage {
		private final long room;
		private final KeyCounter held = new KeyCounter();
		private int asked;

		private Sink(long room) {
			this.room = room;
		}

		static Sink on(IGrid grid, long room) {
			Sink sink = new Sink(room);
			grid.getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(sink));
			return sink;
		}

		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			asked++;
			long taken = Math.min(amount, room - held.get(what));
			if (mode == Actionable.MODULATE && taken > 0) {
				held.add(what, taken);
			}
			return taken;
		}

		@Override
		public void getAvailableStacks(KeyCounter out) {
			out.addAll(held);
		}

		@Override
		public Component getDescription() {
			return Component.literal("sink");
		}
	}

	private HardeningRound54Tests() {
	}
}
