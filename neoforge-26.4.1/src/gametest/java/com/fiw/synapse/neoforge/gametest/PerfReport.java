package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.p2p.P2PCollector;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLink;
import com.fiw.synapse.ring.RingNetwork;
import com.fiw.synapse.ring.RingReadout;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.RingSupply;
import com.fiw.synapse.ring.Rings;
import com.fiw.synapse.scanner.ProblemCollector;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.NetworkGuardService;
import com.fiw.synapse.terminal.EmitterCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.features.GridLinkables;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.AEKeyFilter;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.me.storage.NetworkStorage;

/**
 * Prints what the ticking parts cost on a {@link PerfBase}. Not a test: it only runs with
 * {@code -Pperf=true} and never fails on a number, since those depend on the machine.
 */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class PerfReport {
	private static final String NAME = "perf_report";
	private static final int RING_TICKS = 300;
	private static final int WEARERS = 20;

	private static void run(GameTestHelper helper) {
		ServerPlayer owner = SecurityNetwork.player(helper, "PerfOwner");
		PerfBase base = new PerfBase(helper, owner);
		ManyDevices devices = new ManyDevices(helper, new BlockPos(0, 8, 0), 16, 16);
		PerfMeter meter = new PerfMeter();
		PerfMeter.PerTick ring = meter.new PerTick("ring update, HUD card", 100);
		PerfMeter.PerTick crowd = meter.new PerTick("ring updates in a tick, 20 wearers", 100);
		PerfMeter.PerTick screen = meter.new PerTick("stock keeper screen, 9 rules, new tick", 100);
		List<ServerPlayer> wearers = new ArrayList<>();
		AbstractContainerMenu[] stock = new AbstractContainerMenu[1];
		PerfMeter.PerTick baseScan = meter.new PerTick("problem scan each second, base", 100);
		PerfMeter.PerTick bigScan = meter.new PerTick("problem scan each second, 512", 100);
		helper.startSequence()
				.thenIdle(PerfBase.BOOT_TICKS)
				.thenExecute(() -> {
					base.fill();
					PerfOthers.place(base);
					wear(base, owner);
				})
				.thenIdle(5)
				.thenExecute(() -> loops(base, owner, meter))
				.thenExecute(() -> PerfOthers.report(base, owner, meter))
				.thenExecute(() -> {
					meter.measure("emitter list, 256 emitters", () -> EmitterCollector.collect(devices.grid()));
					meter.measure("tunnel list, 256 tunnels", () -> P2PCollector.collect(devices.grid()));
					scan(base, devices, meter);
					meter.measure("emitter list, 256 emitters", () -> EmitterCollector.collect(devices.grid()));
					meter.measure("tunnel list, 256 tunnels", () -> P2PCollector.collect(devices.grid()));
				})
				.thenExecute(() -> check(helper, RingLink.check(owner, RingContent.slot.get(owner)).online(),
						"the ring is not online"))
				.thenExecuteFor(RING_TICKS, () -> ring.run(() -> RingService.update(owner)))
				.thenExecute(() -> {
					for (int i = 0; i < WEARERS; i++) {
						wearers.add(SecurityNetwork.player(helper, "PerfWearer" + i));
						base.station.addTrusted(wearers.getLast().getUUID(), "PerfWearer" + i);
						wear(base, wearers.getLast());
					}
					stock[0] = base.keeper.createMenu(1, owner.getInventory(), owner);
				})
				.thenExecuteFor(RING_TICKS, () -> crowd.run(() -> wearers.forEach(RingService::update)))
				.thenExecuteFor(RING_TICKS, () -> screen.run(stock[0]::broadcastChanges))
				.thenExecuteFor(RING_TICKS, () -> {
					baseScan.run(() -> scanAt(base, -1, base.grid()));
					bigScan.run(() -> scanAt(base, -2, devices.grid()));
				})
				.thenExecute(() -> {
					ring.done();
					crowd.done();
					screen.done();
					baseScan.done();
					bigScan.done();
					meter.lines().forEach(AppliedSynapse.LOGGER::info);
				})
				.thenSucceed();
	}

	private static void wear(PerfBase base, ServerPlayer owner) {
		BlockPos at = base.accessPoint().above(2);
		owner.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		ItemStack ring = new ItemStack(RingContent.ring.get());
		GridLinkables.get(ring.getItem()).link(ring,
				GlobalPos.of(base.helper.getLevel().dimension(), base.accessPoint()));
		MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(RingCard.HUD)));
		MeRingItem.cards(ring).addItems(new ItemStack(RingContent.creativeEnergyCard.get()));
		((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
		RingContent.slot.set(owner, ring);
	}

	private static void loops(PerfBase base, ServerPlayer owner, PerfMeter meter) {
		var grid = base.grid();
		var keeper = base.keeper;
		var keeperNode = keeper.node().getNode();
		meter.measure("stock keeper tick, no rules", () -> keeper.tickingRequest(keeperNode, 20));
		Item[] rules = { Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.REDSTONE, Items.COAL,
				Items.DIAMOND, Items.LAPIS_LAZULI, Items.EMERALD, Items.STICK };
		for (int row = 0; row < rules.length; row++) {
			keeper.setRuleItem(row, AEItemKey.of(rules[row]));
			keeper.setRuleTarget(row, 1_000_000);
		}
		meter.measure("stock keeper pass, 9 rules", keeper::runRules);

		var importBus = (RuleImportBusPart) base.importBus;
		meter.measure("rule import bus, nothing allowed",
				() -> importBus.tickingRequest(importBus.getGridNode(), 5));
		meter.measure("AE2 import bus, nothing allowed",
				() -> base.aeImportBus.tickingRequest(base.aeImportBus.getGridNode(), 5));
		var exportBus = (RuleExportBusPart) base.exportBus;
		meter.measure("rule export bus, full chest",
				() -> exportBus.tickingRequest(exportBus.getGridNode(), 5));
		meter.measure("rule export bus, full chest, new tick", () -> {
			grid.getStorageService().invalidateCache();
			exportBus.tickingRequest(exportBus.getGridNode(), 5);
		});
		var craftables = HardeningPerfScaleTests.manyKeys(2_000);
		for (int slot = 0; slot < CommunityTerminalPart.PUBLIC_SLOTS; slot++) {
			base.community.publicConfig().setStack(slot, new GenericStack(craftables.get(slot), 1));
		}
		meter.measure("community screen, 2000 craftables", () -> craftables.forEach(base.community::isPublic));
		meter.measure("network listing", () -> {
			grid.getStorageService().invalidateCache();
			grid.getStorageService().getCachedInventory();
		});
		var guard = (NetworkGuardService) NetworkGuard.of(grid);
		check(base.helper, guard.isGuarded(), "no station");
		meter.measure("security service, one tick", guard::onServerEndTick);
		check(base.helper, base.plane.isActive(), "the plane is not online");
		meter.measure("harvesting plane, unripe 9x9",
				() -> base.plane.tickingRequest(base.plane.getGridNode(), 20));

		BlockPos holo = new BlockPos(10, 1, 1);
		meter.measure("holo terminal, 20 ticks", twentyTicks(base.helper,
				base.helper.getBlockEntity(holo, HoloTerminalBlockEntity.class)));
		menus(base, meter);
		var keys = HardeningPerfScaleTests.manyKeys(12_000);
		meter.measure("rule filter, 12000 item types", () -> keys.forEach(importBus.installedFilter()::allows));
		meter.measure("security audit, about 200 devices", guard::audit);
		meter.measure("map survey, no stranger", () -> NetworkMapCollector.collect(owner, grid, RingContent.slot.get(owner)));
		meter.measure("ring supply count", () -> RingSupply.scan(
				new RingNetwork(grid, owner, Rings.worn(owner)), true));
		var supply = RingSupply.scan(new RingNetwork(grid, owner, Rings.worn(owner)), true);
		meter.measure("ring readout", () -> RingReadout.network(grid, supply, 0));
		var storageBus = (RuleStorageBusPart) base.storageBus;
		meter.measure("rule storage bus, idle check",
				() -> storageBus.tickingRequest(storageBus.getGridNode(), 5));
		meter.measure("AE2 storage bus, idle check",
				() -> base.aeStorageBus.tickingRequest(base.aeStorageBus.getGridNode(), 5));
		storageOps(base, meter);
		networkOps(base, meter);
		working(base, meter);
		LongRunTests.report(base, meter, mounted((RuleStorageBusPart) base.storageBus));
		var pylon = base.helper.getBlockEntity(new BlockPos(16, 1, 1), ChargingPylonBlockEntity.class);
		meter.measure("charging pylon, nobody near", () -> pylon.chargeNearby(10));
	}

	/** What the mod adds to every move on any network, and to the list of craftables each open terminal asks for. */
	private static void networkOps(PerfBase base, PerfMeter meter) {
		var stone = AEItemKey.of(Items.STONE);
		var machine = IActionSource.ofMachine(base.keeper);
		NetworkStorage bare = new NetworkStorage();
		meter.measure("a move on an empty network", () -> bare.extract(stone, 64, Actionable.SIMULATE, machine));
		var crafting = base.grid().getCraftingService();
		List<IPatternDetails> patterns = HardeningPerfScaleTests.manyKeys(2_000).stream()
				.map(key -> PatternDetailsHelper.decodePattern(PatternDetailsHelper.encodeProcessingPattern(
						List.of(new GenericStack(stone, 1)), List.of(new GenericStack(key, 1))), base.helper.getLevel()))
				.toList();
		ICraftingProvider provider = new ICraftingProvider() {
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
		};
		crafting.addGlobalCraftingProvider(provider);
		Runnable list = () -> crafting.getCraftables(AEKeyFilter.none());
		meter.measure("2000 craftables", list);
		SwitchedOff.during("network_map", () -> meter.measure("2000 craftables, a feature off", list));
		SwitchedOff.during("me_stock_keeper", () -> meter.measure("2000 craftables, keeper off", list));
		crafting.removeGlobalCraftingProvider(provider);
	}

	/** What each insert and extract on the network costs per storage bus, ours next to AE2's. */
	private static void storageOps(PerfBase base, PerfMeter meter) {
		var source = IActionSource.empty();
		MEStorage ours = mounted((IStorageProvider) base.storageBus);
		MEStorage theirs = mounted(base.aeStorageBus);
		AEKey inChest = ours.getAvailableStacks().getFirstKey();
		AEKey denied = AEFluidKey.of(Fluids.WATER);
		meter.measure("rule storage bus, try an extract", () -> ours.extract(inChest, 64, Actionable.SIMULATE, source));
		meter.measure("AE2 storage bus, try an extract", () -> theirs.extract(inChest, 64, Actionable.SIMULATE, source));
		meter.measure("rule storage bus, try an insert", () -> ours.insert(inChest, 64, Actionable.SIMULATE, source));
		meter.measure("AE2 storage bus, try an insert", () -> theirs.insert(inChest, 64, Actionable.SIMULATE, source));
		meter.measure("rule storage bus, denied key", () -> ours.insert(denied, 64, Actionable.SIMULATE, source));
		meter.measure("rule storage bus, list", ours::getAvailableStacks);
		meter.measure("AE2 storage bus, list", theirs::getAvailableStacks);
		var cards = ((IUpgradeableObject) base.storageBus).getUpgrades();
		ItemStack regulator = new ItemStack(CardContent.regulator.get());
		RegulatorCardItem.setLimit(regulator, 10_000);
		cards.addItems(regulator);
		MEStorage regulated = mounted((IStorageProvider) base.storageBus);
		meter.measure("rule storage bus, regulated insert",
				() -> regulated.insert(inChest, 64, Actionable.SIMULATE, source));
	}

	/** One operation of a bus that moves cobblestone, each time in a tick in which nobody read the network's list yet. */
	private static void working(PerfBase base, PerfMeter meter) {
		var storage = base.grid().getStorageService();
		var cobblestone = AEItemKey.of(Items.COBBLESTONE);
		var exportBus = (RuleExportBusPart) base.exportBus;
		var importBus = (RuleImportBusPart) base.importBus;
		setFilter(base.exportBus);
		setFilter(base.importBus);
		meter.measure("rule export bus at work", () -> {
			base.refill(4, false);
			storage.getInventory().insert(cobblestone, 64, Actionable.MODULATE, IActionSource.empty());
			storage.invalidateCache();
			exportBus.tickingRequest(exportBus.getGridNode(), 5);
		});
		meter.measure("AE2 export bus at work", () -> {
			base.refill(-8, false);
			storage.getInventory().insert(cobblestone, 64, Actionable.MODULATE, IActionSource.empty());
			storage.invalidateCache();
			base.aeExportBus.tickingRequest(base.aeExportBus.getGridNode(), 5);
		});
		base.aeImportBus.getConfig().clear();
		meter.measure("rule import bus at work", () -> {
			base.refill(2, true);
			importBus.tickingRequest(importBus.getGridNode(), 5);
		});
		meter.measure("AE2 import bus at work", () -> {
			base.refill(-4, true);
			base.aeImportBus.tickingRequest(base.aeImportBus.getGridNode(), 5);
		});
	}

	private static void setFilter(IPart bus) {
		var cards = ((IUpgradeableObject) bus).getUpgrades();
		cards.setItemDirect(0, BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:cobblestone", true)));
	}

	private static MEStorage mounted(IStorageProvider provider) {
		MEStorage[] found = new MEStorage[1];
		provider.mountInventories((storage, priority) -> found[0] = storage);
		return found[0];
	}

	/** A full look for problems, which a ring with the HUD card asks for once a second. */
	private static void scan(PerfBase base, ManyDevices devices, PerfMeter meter) {
		// A place is only scanned once a tick, so each of these scans is the first of a new place.
		int[] at = new int[1];
		meter.measure("problem scan, base", () -> scanAt(base, at[0]++, base.grid()));
		meter.measure("problem scan, 512 devices", () -> scanAt(base, at[0]++, devices.grid()));
	}

	private static void scanAt(PerfBase base, int place, IGrid grid) {
		var level = base.helper.getLevel();
		ProblemCollector.scan(level.getServer(), new GridLink(level.dimension(), new BlockPos(place, 0, 0)), grid,
				ScannerSettings.DEFAULTS);
	}

	/** One tick of an open screen with nothing happening. */
	private static void menus(PerfBase base, PerfMeter meter) {
		ServerPlayer viewer = SecurityNetwork.player(base.helper, "PerfViewer");
		var stock = base.keeper.createMenu(1, viewer.getInventory(), viewer);
		meter.measure("stock keeper screen, one tick", stock::broadcastChanges);
		for (int i = 0; i < 1000; i++) {
			base.community.record(LogEntry.move(i * 60_000L, new UUID(0, i % 7), "Visitor" + i % 7,
					LogEntry.Action.TAKE, AEItemKey.of(Items.IRON_INGOT), 1 + i));
		}
		var log = new CommunityLogMenu(CommunityContent.logMenu.get(), 1, viewer.getInventory(), base.community);
		meter.measure("community log screen, one tick", log::broadcastChanges);
	}

	@SuppressWarnings("unchecked")
	private static <T extends BlockEntity> Runnable twentyTicks(GameTestHelper helper, T entity) {
		var state = entity.getBlockState();
		var ticker = (BlockEntityTicker<T>) ((EntityBlock) state.getBlock()).getTicker(helper.getLevel(), state,
				(BlockEntityType<T>) entity.getType());
		return () -> {
			for (int i = 0; i < 20; i++) {
				ticker.tick(helper.getLevel(), entity.getBlockPos(), entity.getBlockState(), entity);
			}
		};
	}

	private static boolean enabled() {
		return !System.getProperty("applied_synapse.perf", "false").equals("false");
	}

	@SubscribeEvent
	static void function(RegisterEvent event) {
		if (enabled()) {
			event.register(Registries.TEST_FUNCTION, AppliedSynapse.id(NAME), () -> PerfReport::run);
		}
	}

	@SubscribeEvent
	static void test(RegisterGameTestsEvent event) {
		if (!enabled()) {
			return;
		}
		Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(AppliedSynapse.id("perf"),
				new TestEnvironmentDefinition.AllOf());
		Identifier id = AppliedSynapse.id(NAME);
		ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id);
		event.registerTest(id, data -> new FunctionGameTestInstance(function, data),
				new TestData<>(environment, net.minecraft.world.level.Level.OVERWORLD, Identifier.withDefaultNamespace("empty"), 2400, 0, true, Rotation.NONE,
						false, 1, 1, false, 64));
	}

	private PerfReport() {
	}
}
