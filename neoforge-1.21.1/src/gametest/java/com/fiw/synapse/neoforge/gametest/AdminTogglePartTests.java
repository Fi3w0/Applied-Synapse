package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/**
 * Admin toggles on parts and cards that are already placed: switched off, they stop working at
 * once, and come back when switched on. Every check runs inside one tick and restores the toggle
 * in {@code finally}, because toggles are global and other tests run at the same time.
 */
final class AdminTogglePartTests {
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);

	private AdminTogglePartTests() {
	}

	/** A lit Analog Level Emitter goes dark when switched off and lights again when switched on. */
	static void placedEmitterStops(GameTestHelper helper) {
		AnalogLevelEmitterPart emitter = AutomationNetwork.build(helper,
				(IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
		String id = "analog_level_emitter";
		helper.startSequence()
				.thenIdle(AutomationNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					emitter.getConfig().addFilter(Items.COBBLESTONE);
					emitter.setBounds(0, 100);
					AutomationNetwork.insert(helper, emitter, AEItemKey.of(Items.COBBLESTONE), 200);
				})
				.thenWaitUntil(() -> check(helper, emitter.isProvidingWeakPower() == 15, "emitter not lit"))
				.thenExecute(() -> {
					var node = emitter.getGridNode();
					try {
						FeatureToggleManager.setEnabled(id, false);
						emitter.tickingRequest(node, 20);
						check(helper, emitter.isProvidingWeakPower() == 0,
								"switched-off emitter still gives " + emitter.isProvidingWeakPower());
					} finally {
						FeatureToggleManager.setEnabled(id, true);
					}
					emitter.tickingRequest(node, 20);
					check(helper, emitter.isProvidingWeakPower() == 15, "emitter did not light again");
				})
				.thenSucceed();
	}

	/**
	 * A Rule Storage Bus stops serving its chest when the bus, or the Rule Filter in it, is switched
	 * off; a switched-off Regulator Card no longer limits it.
	 */
	static void placedStorageBusAndCardsStop(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		ItemStack regulator = new ItemStack(CardContent.regulator.get());
		RegulatorCardItem.setLimit(regulator, 2);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
					bus.getUpgrades().addItems(regulator);
				})
				.thenWaitUntil(() -> check(helper, listed(helper, bus) == 3, "the chest's gold is not listed"))
				.thenExecute(() -> {
					try {
						FeatureToggleManager.setEnabled("me_rule_storage_bus", false);
						check(helper, listed(helper, bus) == 0, "switched-off storage bus still lists the chest");
						FeatureToggleManager.setEnabled("me_rule_storage_bus", true);
						FeatureToggleManager.setEnabled("rule_filter", false);
						check(helper, listed(helper, bus) == 0, "switched-off Rule Filter still lets gold through");
						FeatureToggleManager.setEnabled("rule_filter", true);
						check(helper, bus.regulatorLimit() == 2, "regulator limit should be 2: " + bus.regulatorLimit());
						FeatureToggleManager.setEnabled("regulator_card", false);
						check(helper, bus.regulatorLimit() == -1,
								"switched-off Regulator Card still limits: " + bus.regulatorLimit());
					} finally {
						FeatureToggleManager.setEnabled("me_rule_storage_bus", true);
						FeatureToggleManager.setEnabled("rule_filter", true);
						FeatureToggleManager.setEnabled("regulator_card", true);
					}
					check(helper, listed(helper, bus) == 3 && bus.regulatorLimit() == 2,
							"switched back on, the bus did not work again");
				})
				.thenSucceed();
	}

	/** Already-open screens invalidate and Holo Terminal storage closes when their toggle turns off. */
	static void openMenusCloseWhenDisabled(GameTestHelper helper) {
		BlockPos cellPos = new BlockPos(0, 1, 1);
		BlockPos drivePos = new BlockPos(1, 1, 1);
		BlockPos holoPos = new BlockPos(2, 1, 1);
		BlockPos stationPos = new BlockPos(1, 1, 2);
		BlockPos keeperPos = new BlockPos(2, 1, 2);
		helper.setBlock(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(drivePos, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(holoPos, HoloContent.block.get());
		helper.setBlock(stationPos, SecurityContent.block.get());
		helper.setBlock(keeperPos, StockContent.block.get());

		ServerPlayer owner = SecurityNetwork.player(helper, "ToggleMenuOwner");
		owner.setPos(Vec3.atBottomCenterOf(helper.absolutePos(keeperPos).south()));
		SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(stationPos));
		station.placedBy(owner);
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(keeperPos));

		helper.startSequence()
				.thenIdle(45)
				.thenExecute(() -> {
					HoloTerminalBlockEntity holo = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holoPos));
					holo.node().getGrid().getStorageService().getInventory()
							.insert(GOLD, 10, Actionable.MODULATE, IActionSource.empty());
					var stationMenu = station.createMenu(1, owner.getInventory(), owner);
					var keeperMenu = keeper.createMenu(2, owner.getInventory(), owner);
					var ringMenu = new RingMenu(3, owner.getInventory());
					owner.getInventory().selected = 0;
					owner.getInventory().setItem(0, new ItemStack(FilterContent.item.get()));
					var filterMenu = new RuleFilterMenu(4, owner.getInventory());

					check(helper, stationMenu.stillValid(owner) && keeperMenu.stillValid(owner)
							&& ringMenu.stillValid(owner) && filterMenu.stillValid(owner),
							"menus not valid while enabled");
					check(helper, holo.getInventory().getAvailableStacks().get(GOLD) == 10,
							"holo terminal did not see gold while enabled");
					try {
						FeatureToggleManager.setEnabled("me_security_station", false);
						check(helper, !stationMenu.stillValid(owner), "disabled StationMenu stayed valid");
						FeatureToggleManager.setEnabled("me_stock_keeper", false);
						check(helper, !keeperMenu.stillValid(owner), "disabled StockKeeperMenu stayed valid");
						FeatureToggleManager.setEnabled("me_ring", false);
						check(helper, !ringMenu.stillValid(owner), "disabled RingMenu stayed valid");
						FeatureToggleManager.setEnabled("rule_filter", false);
						check(helper, !filterMenu.stillValid(owner), "disabled RuleFilterMenu stayed valid");
						FeatureToggleManager.setEnabled("holo_terminal", false);
						check(helper, holo.getInventory().getAvailableStacks().get(GOLD) == 0,
								"disabled Holo Terminal still exposed network storage");
					} finally {
						FeatureToggleManager.setEnabled("me_security_station", true);
						FeatureToggleManager.setEnabled("me_stock_keeper", true);
						FeatureToggleManager.setEnabled("me_ring", true);
						FeatureToggleManager.setEnabled("rule_filter", true);
						FeatureToggleManager.setEnabled("holo_terminal", true);
					}
					check(helper, stationMenu.stillValid(owner) && keeperMenu.stillValid(owner)
							&& ringMenu.stillValid(owner) && filterMenu.stillValid(owner)
							&& holo.getInventory().getAvailableStacks().get(GOLD) == 10,
							"re-enabled menus or holo storage did not recover");
				})
				.thenSucceed();
	}

	/** Gold the network lists right now, read live rather than from the per-tick cache. */
	private static long listed(GameTestHelper helper, RuleStorageBusPart bus) {
		KeyCounter all = new KeyCounter();
		BusNetwork.grid(helper, bus).getStorageService().getInventory().getAvailableStacks(all);
		return all.get(GOLD);
	}
}
