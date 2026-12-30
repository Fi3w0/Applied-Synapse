package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.BreakStockTests.insert;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockTrouble;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;

/** A part that stands still says why on its own screen, without Jade. */
final class StandstillTests {
	private static final BlockPos DRIVE = new BlockPos(1, 1, 1);
	private static final BlockPos ENERGY = new BlockPos(0, 1, 1);
	/** A bus at rest looks again this often. */
	private static final int BUS_REST = 60;

	/** An Import Bus: nothing wrong, then a network without room, no inventory, and no power. */
	static void importBus(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		helper.startSequence().thenIdle(BusNetwork.BOOT_TICKS).thenExecute(() -> {
			expect(helper, "without a filter", null, busMenu(helper, bus).trouble);
			check(helper, busMenu(helper, bus).lastMoved == null, "a move before the first");
			bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
			BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 16));
		}).thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0, "iron still there"))
				.thenExecute(() -> {
					expect(helper, "at work", null, busMenu(helper, bus).trouble);
					expect(helper, "last moved", "last_moved", busMenu(helper, bus).lastMoved);
					DriveBlockEntity.class.cast(helper.getBlockEntity(DRIVE)).getInternalInventory()
							.setItemDirect(0, ItemStack.EMPTY);
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 16));
				})
				.thenWaitUntil(() -> expect(helper, "without room", "stuck_refused", busMenu(helper, bus).trouble))
				.thenExecute(() -> helper.setBlock(BusNetwork.CHEST, Blocks.AIR))
				.thenWaitUntil(() -> expect(helper, "without a chest", "idle_no_target", busMenu(helper, bus).trouble))
				.thenExecute(() -> helper.setBlock(ENERGY, Blocks.AIR))
				.thenWaitUntil(() -> expect(helper, "without power", "offline", busMenu(helper, bus).trouble))
				.thenSucceed();
	}

	/** An Export Bus told to fill up to 0 has an inventory in front, so that is not what it should complain about. */
	static void exportLimitOfZero(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		helper.startSequence().thenIdle(BusNetwork.BOOT_TICKS).thenExecute(() -> {
			bus.getUpgrades().addItems(BusNetwork.filterCard(true));
			bus.getUpgrades().addItems(RegulatorTests.regulator(0));
		}).thenIdle(BUS_REST).thenExecute(() -> {
			expect(helper, "with a limit of 0", "idle_zero_limit", busMenu(helper, bus).trouble);
			bus.getUpgrades().clear();
			bus.getUpgrades().addItems(BusNetwork.filterCard(true));
		}).thenWaitUntil(() -> expect(helper, "without the limit", null, busMenu(helper, bus).trouble)).thenSucceed();
	}

	/** A plane without room for ripe wheat, then with room, then with nothing left to harvest. */
	static void plane(GameTestHelper helper) {
		BlockPos cable = new BlockPos(2, 3, 2);
		FarmingTestRig rig = new FarmingTestRig(helper, cable, Direction.DOWN, false);
		rig.set(2, 1, 2, FarmingTestRig.farmland());
		rig.set(2, 2, 2, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			check(helper, !planeMenu(helper, rig.plane).findsNothing, "a plane without a module looks for crops");
			rig.install(FarmingContent.cropHarvesterModule.get(), 1);
		}).thenWaitUntil(() -> {
			expect(helper, "a full network", "stuck_room", planeMenu(helper, rig.plane).trouble);
			check(helper, !planeMenu(helper, rig.plane).findsNothing, "ripe wheat is not nothing");
		}).thenExecute(() -> DriveBlockEntity.class.cast(helper.getBlockEntity(cable.above())).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack()))
				.thenWaitUntil(() -> {
					rig.expect(2, 2, 2, Blocks.AIR);
					expect(helper, "after the harvest", null, planeMenu(helper, rig.plane).trouble);
					check(helper, planeMenu(helper, rig.plane).findsNothing, "the bare field goes unsaid");
				}).thenSucceed();
	}

	/** Too few without a pattern, too many without a chest; both go away with their cause. */
	static void keeper(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			keeper.setRuleItem(0, AEItemKey.of(Items.STICK));
			keeper.setRuleTarget(0, 4);
			keeper.setRuleItem(1, AEItemKey.of(Items.DIRT));
			keeper.setRuleTarget(1, 0);
			insert(helper, keeper, Items.DIRT, 200);
			keeper.runRules();
			expect(helper, keeper, 0, StockTrouble.NONE);
			expect(helper, keeper, 1, StockTrouble.NONE);

			keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true));
			keeper.setRuleOptions(1, RuleOptions.NONE.withMax(50));
			keeper.runRules();
			expect(helper, keeper, 0, StockTrouble.NO_PATTERN);
			expect(helper, keeper, 1, StockTrouble.NO_INVENTORY);

			keeper.setRuleOptions(0, RuleOptions.NONE);
			expect(helper, keeper, 0, StockTrouble.NONE);
			helper.setBlock(KEEPER.above(), Blocks.CHEST);
			keeper.runRules();
			expect(helper, keeper, 1, StockTrouble.NONE);
		}).thenSucceed();
	}

	/** The amounts and reasons on the screen come from the right row. */
	private static void expect(GameTestHelper helper, StockKeeperBlockEntity keeper, int row, StockTrouble expected) {
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		var menu = (StockKeeperMenu) keeper.createMenu(1, player.getInventory(), player);
		check(helper, menu.trouble(row) == expected, "row " + row + " says " + menu.trouble(row) + ", not " + expected);
	}

	private static RuleBusMenu busMenu(GameTestHelper helper, RuleBusHost bus) {
		var menu = new RuleBusMenu(BusContent.menu.get(), 1,
				helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), bus);
		menu.broadcastChanges();
		return menu;
	}

	private static HarvestPlaneMenu planeMenu(GameTestHelper helper, HarvestPlanePart plane) {
		var menu = new HarvestPlaneMenu(FarmingContent.menu.get(), 1,
				helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), plane);
		menu.broadcastChanges();
		return menu;
	}

	/** @param end how the key of the line ends, or null for no line */
	private static void expect(GameTestHelper helper, String when, String end, Component line) {
		String key = line != null && line.getContents() instanceof TranslatableContents text ? text.getKey() : null;
		check(helper, end == null ? line == null : key != null && key.endsWith(end), when + " the screen says " + key);
	}

	private StandstillTests() {
	}
}
