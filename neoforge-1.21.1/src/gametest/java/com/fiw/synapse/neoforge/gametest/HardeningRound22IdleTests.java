package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.HashMap;
import java.util.Map;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Hardening round 22: idle tick elimination and fast paths for emitters, Rule buses and Stock Keeper. */
final class HardeningRound22IdleTests {
	private static final int BOOT_TICKS = 50;
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey IRON_BLOCK = AEItemKey.of(Items.IRON_BLOCK);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey DIRT = AEItemKey.of(Items.DIRT);

	private HardeningRound22IdleTests() {
	}

	/**
	 * An Analog Level Emitter is storage-event driven and must sleep while idle (0 ticks over 60
	 * ticks), yet still react immediately to stock changes and live admin toggle switches.
	 */
	@SuppressWarnings("unchecked")
	static void emitterSleepsAndToggleWakes(GameTestHelper helper) {
		AnalogLevelEmitterPart emitter = AutomationNetwork.build(helper,
				(IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
		long[] ticksBefore = new long[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					emitter.getConfig().addFilter(Items.COBBLESTONE);
					emitter.setBounds(0, 100);
					AutomationNetwork.insert(helper, emitter, COBBLE, 200);
				})
				.thenWaitUntil(() -> check(helper, emitter.isProvidingWeakPower() == 15, "emitter not lit"))
				.thenExecute(() -> {
					TickRateModulation mod = emitter.tickingRequest(emitter.getGridNode(), 20);
					check(helper, mod == TickRateModulation.SLEEP,
							"idle Analog Level Emitter should SLEEP, got " + mod);
					ticksBefore[0] = emitter.tickCount();
				})
				.thenIdle(60)
				.thenExecute(() -> {
					long delta = emitter.tickCount() - ticksBefore[0];
					check(helper, delta == 0,
							"idle Analog Level Emitter ticked " + delta + " times in 60 ticks");
					try {
						FeatureToggleManager.setEnabled("analog_level_emitter", false);
						check(helper, emitter.isProvidingWeakPower() == 0,
								"disabled Analog Level Emitter stayed lit without polling");
					} finally {
						FeatureToggleManager.setEnabled("analog_level_emitter", true);
					}
					check(helper, emitter.isProvidingWeakPower() == 15,
							"re-enabled Analog Level Emitter did not light again immediately");
				})
				.thenSucceed();
	}

	/**
	 * Unfiltered Rule buses must sleep; Regulator N=0 on Export Bus skips network scans; Storage Bus
	 * rejects non-matching keys before checking world/chunk state and Regulator N=0 skips target reads.
	 */
	static void ruleBusesIdleAndFilterFastpath(GameTestHelper helper) {
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());

		BlockPos impPos = new BlockPos(2, 1, 1);
		BlockPos expPos = new BlockPos(3, 1, 1);
		BlockPos stoPos = new BlockPos(4, 1, 1);
		for (BlockPos p : new BlockPos[] { impPos, expPos, stoPos }) {
			PartHelper.setPart(helper.getLevel(), helper.absolutePos(p), null, null,
					AEParts.GLASS_CABLE.item(AEColor.BLUE));
			helper.setBlock(p.south(), Blocks.CHEST);
		}
		RuleImportBusPart importBus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(impPos),
				Direction.SOUTH, null, BusContent.importBus.get());
		RuleExportBusPart exportBus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(expPos),
				Direction.SOUTH, null, BusContent.exportBus.get());
		RuleStorageBusPart storageBus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(stoPos),
				Direction.SOUTH, null, BusContent.storageBus.get());
		check(helper, importBus != null && exportBus != null && storageBus != null, "rule buses not placed");

		// Second storage bus facing an ME Interface backed by a counting storage (for Regulator N=0 check).
		BlockPos subBusPos = new BlockPos(2, 1, 4);
		BlockPos ifacePos = new BlockPos(3, 1, 4);
		helper.setBlock(new BlockPos(1, 1, 4), AEBlocks.CREATIVE_ENERGY_CELL.block());
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(subBusPos), null, null,
				AEParts.GLASS_CABLE.item(AEColor.LIME));
		RuleStorageBusPart subBus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(subBusPos),
				Direction.EAST, null, BusContent.storageBus.get());
		helper.setBlock(ifacePos, AEBlocks.INTERFACE.block());
		helper.setBlock(new BlockPos(4, 1, 4), AEBlocks.CREATIVE_ENERGY_CELL.block());
		check(helper, subBus != null, "sub storage bus not placed");

		ChestBlockEntity.class.cast(helper.getBlockEntity(impPos.south())).setItem(0, new ItemStack(Items.IRON_INGOT, 8));
		ChestBlockEntity.class.cast(helper.getBlockEntity(stoPos.south())).setItem(0, new ItemStack(Items.GOLD_INGOT, 4));
		CountingStorage subStorage = new CountingStorage(Map.of(GOLD, 10L));

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					// 1. All three unfiltered Rule buses return SLEEP even while facing real chests.
					check(helper, importBus.tickingRequest(importBus.getMainNode().getNode(), 20)
							== TickRateModulation.SLEEP, "unfiltered Rule Import Bus should SLEEP");
					check(helper, exportBus.tickingRequest(exportBus.getMainNode().getNode(), 20)
							== TickRateModulation.SLEEP, "unfiltered Rule Export Bus should SLEEP");
					check(helper, storageBus.tickingRequest(storageBus.getMainNode().getNode(), 20)
							== TickRateModulation.SLEEP, "unfiltered Rule Storage Bus should SLEEP");

					var grid = storageBus.getMainNode().getGrid();
					grid.getStorageService().getInventory().insert(IRON, 32, Actionable.MODULATE,
							IActionSource.empty());

					// 2. Export Bus with Rule Filter + Regulator N=0 performs 0 candidate scans.
					exportBus.getUpgrades().addItems(BusNetwork.filterCard(true));
					ItemStack regZero = new ItemStack(CardContent.regulator.get());
					RegulatorCardItem.setLimit(regZero, 0);
					exportBus.getUpgrades().addItems(regZero);
					long scansBefore = exportBus.networkScanCount();
					exportBus.tickingRequest(exportBus.getMainNode().getNode(), 20);
					check(helper, exportBus.networkScanCount() == scansBefore,
							"Rule Export Bus with Regulator N=0 scanned network storage");

					// 3. Storage Bus with gold-only filter skips targetAlive() on unrelated network inserts.
					storageBus.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", true)));
					storageBus.setPriority(10);
					storageBus.tickingRequest(storageBus.getMainNode().getNode(), 20);
					long checksBefore = storageBus.targetCheckCount();
					grid.getStorageService().getInventory().insert(DIRT, 8, Actionable.MODULATE,
							IActionSource.empty());
					grid.getStorageService().getInventory().insert(COBBLE, 8, Actionable.MODULATE,
							IActionSource.empty());
					check(helper, storageBus.targetCheckCount() == checksBefore,
							"Rule Storage Bus ran " + (storageBus.targetCheckCount() - checksBefore)
									+ " world target checks for non-matching keys");

					// 4. Regulator N=0 on Storage Bus skips getAvailableStacks on insert.
					var subNode = appeng.blockentity.misc.InterfaceBlockEntity.class.cast(helper.getBlockEntity(ifacePos))
							.getGridNode(Direction.EAST);
					check(helper, subNode != null && subNode.getGrid() != null, "subnetwork not active");
					subNode.getGrid().getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(subStorage));
					subBus.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", true)));
					subBus.getUpgrades().addItems(regZero.copy());
					subBus.setPriority(10);
					subBus.tickingRequest(subBus.getMainNode().getNode(), 20);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					subStorage.resetCounts();
					long inserted = subBus.getMainNode().getGrid().getStorageService().getInventory()
							.insert(GOLD, 4, Actionable.MODULATE, IActionSource.empty());
					check(helper, inserted == 0, "Regulator N=0 storage bus accepted gold: " + inserted);
					check(helper, subStorage.listCalls == 0,
							"Regulator N=0 storage bus called getAvailableStacks " + subStorage.listCalls + " times");
				})
				.thenSucceed();
	}

	/**
	 * An idle Stock Keeper pass must not repeat full-network simulated extractions for the same key
	 * across cap/refill/compress/craft, and must skip extraction completely for a no-op row.
	 */
	static void stockKeeperSingleCountPerRow(GameTestHelper helper) {
		BlockPos cellPos = new BlockPos(0, 1, 1);
		BlockPos keeperPos = new BlockPos(1, 1, 1);
		helper.setBlock(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(keeperPos, StockContent.block.get());

		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(keeperPos));
		keeper.setRuleItem(0, IRON);
		keeper.setRuleTarget(0, 64);
		keeper.setRuleOptions(0, new RuleOptions(true, true, 200, true));
		// Non-compressible item with max=0 and craft=false: nothing to do on this row.
		keeper.setRuleItem(1, COBBLE);
		keeper.setRuleTarget(1, 64);
		keeper.setRuleOptions(1, new RuleOptions(false, false, 0, false));

		CountingStorage storage = new CountingStorage(Map.of(IRON, 64L, IRON_BLOCK, 10L, COBBLE, 32L));

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var grid = keeper.node().getGrid();
					check(helper, grid != null && keeper.node().isActive(), "stock keeper not active");
					grid.getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(storage));
				})
				.thenIdle(5)
				.thenExecute(() -> {
					storage.resetCounts();
					keeper.runRules();
					check(helper, storage.simExtracts(IRON) <= 1 && storage.simExtracts(IRON_BLOCK) <= 1,
							"idle Stock Keeper over-counted storage: iron=" + storage.simExtracts(IRON)
									+ ", iron_block=" + storage.simExtracts(IRON_BLOCK));
					check(helper, storage.simExtracts(COBBLE) == 0,
							"no-op Stock Keeper row still counted storage: cobble=" + storage.simExtracts(COBBLE));

					// Over max still caps cleanly and updates counts for the rest of the pass.
					storage.amounts.put(IRON, 500L);
					keeper.runRules();
					check(helper, storage.amounts.getOrDefault(IRON, 0L) < 500L,
							"Stock Keeper did not void excess above max");
				})
				.thenSucceed();
	}

	private static final class CountingStorage implements MEStorage {
		final Map<AEKey, Long> amounts = new HashMap<>();
		final Map<AEKey, Long> simExtractCalls = new HashMap<>();
		long listCalls;

		CountingStorage(Map<AEKey, Long> initial) {
			amounts.putAll(initial);
		}

		void resetCounts() {
			simExtractCalls.clear();
			listCalls = 0;
		}

		long simExtracts(AEKey key) {
			return simExtractCalls.getOrDefault(key, 0L);
		}

		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (mode == Actionable.MODULATE) {
				amounts.merge(what, amount, Long::sum);
			}
			return amount;
		}

		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (mode == Actionable.SIMULATE) {
				simExtractCalls.merge(what, 1L, Long::sum);
			}
			long have = amounts.getOrDefault(what, 0L);
			long taken = Math.min(have, amount);
			if (mode == Actionable.MODULATE && taken > 0) {
				amounts.put(what, have - taken);
			}
			return taken;
		}

		@Override
		public void getAvailableStacks(KeyCounter out) {
			listCalls++;
			amounts.forEach(out::add);
		}

		@Override
		public Component getDescription() {
			return Component.literal("CountingStorage");
		}
	}
}
