package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Hardening round 2: no-channel conservation and real extract-only / insert-only neighbours. */
final class HardeningChannelTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey IRON_BLOCK = AEItemKey.of(Items.IRON_BLOCK);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);

	/**
	 * Over-channelled branch off a Controller (>8 devices behind one glass cable): the Drive stays
	 * online with 200 iron and 32 gold, while unchanneled Rule Import/Export Bus, Stock Keeper and
	 * Harvesting Plane move/harvest nothing until channels are freed, then conserve every item.
	 */
	static void noChannelConservesItemsUntilRestored(GameTestHelper helper) {
		helper.setBlock(new BlockPos(0, 2, 0), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(0, 1, 0), AEBlocks.DRIVE.block());
		helper.setBlock(new BlockPos(1, 1, 0), AEBlocks.CONTROLLER.block());
		ItemStack cell = AEItems.ITEM_CELL_64K.stack();
		StorageCells.getCellInventory(cell, null).insert(GOLD, 32, Actionable.MODULATE, IActionSource.empty());
		StorageCells.getCellInventory(cell, null).insert(IRON, 200, Actionable.MODULATE, IActionSource.empty());
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(0, 1, 0)))
				.getInternalInventory().setItemDirect(0, cell);

		// Two glass cables (8 channels) lead from the Controller to our branch, with 8 interface
		// parts on them. AE2 walks cables first and then serves devices in cable order, so these
		// always come before the branch. Interface blocks beside the branch only won most times.
		List<IPart> hogs = new ArrayList<>();
		BlockPos[] trunk = { new BlockPos(2, 1, 0), new BlockPos(3, 1, 0) };
		Direction[][] faces = { { Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH },
				{ Direction.UP, Direction.DOWN, Direction.NORTH, Direction.EAST } };
		for (int i = 0; i < trunk.length; i++) {
			PartHelper.setPart(helper.getLevel(), helper.absolutePos(trunk[i]), null, null,
					AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			for (Direction face : faces[i]) {
				hogs.add(PartHelper.setPart(helper.getLevel(), helper.absolutePos(trunk[i]), face, null,
						AEParts.INTERFACE.asItem()));
			}
		}

		// Attach our parts further down the saturated branch (x=3, z=1..2 and x=4, z=1).
		BlockPos busPos = new BlockPos(3, 1, 1);
		BlockPos impChest = new BlockPos(4, 1, 1);
		BlockPos expChest = new BlockPos(3, 1, 2);
		BlockPos keeperPos = new BlockPos(3, 2, 1);
		BlockPos planeCable = new BlockPos(3, 3, 1);
		helper.setBlock(impChest, Blocks.CHEST);
		helper.setBlock(expChest, Blocks.CHEST);
		helper.setBlock(keeperPos, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(TestCompat.at(helper, keeperPos));
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(busPos), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RuleImportBusPart imp = PartHelper.setPart(helper.getLevel(), helper.absolutePos(busPos), Direction.EAST, null,
				BusContent.importBus.get());
		RuleExportBusPart exp = PartHelper.setPart(helper.getLevel(), helper.absolutePos(busPos), Direction.SOUTH, null,
				BusContent.exportBus.get());
		helper.setBlock(new BlockPos(4, 2, 1), FarmingTestRig.farmland());
		helper.setBlock(new BlockPos(4, 3, 1), ((CropBlock) Blocks.WHEAT).getStateForAge(7));
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(planeCable), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		HarvestPlanePart plane = PartHelper.setPart(helper.getLevel(), helper.absolutePos(planeCable), Direction.EAST,
				null, FarmingContent.plane.get());

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity drive = DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(0, 1, 0)));
					check(helper, drive.getMainNode().isActive(), "drive must be online on controller");
					ChestBlockEntity.class.cast(TestCompat.at(helper, impChest))
							.setItem(0, new ItemStack(Items.IRON_INGOT, 20));
					imp.getUpgrades().addItems(BusNetwork.filterCard(true));
					exp.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", true)));
					plane.getUpgrades().addItems(new ItemStack(FarmingContent.cropHarvesterModule.get()));
					keeper.setRuleItem(0, IRON);
					keeper.setRuleTarget(0, 10);
					keeper.runRules();
					check(helper, !imp.getMainNode().isActive() && !exp.getMainNode().isActive()
							&& !keeper.node().isActive() && !plane.isActive(),
							"branch devices unexpectedly got channels: import " + imp.getMainNode().isActive() + ", export "
									+ exp.getMainNode().isActive() + ", keeper " + keeper.node().isActive() + ", plane " + plane.isActive());
				})
				.thenIdle(50)
				.thenExecute(() -> {
					check(helper, ChestBlockEntity.class.cast(TestCompat.at(helper, impChest))
							.countItem(Items.IRON_INGOT) == 20, "unchanneled import moved iron");
					check(helper, ChestBlockEntity.class.cast(TestCompat.at(helper, expChest))
							.countItem(Items.GOLD_INGOT) == 0, "unchanneled export moved gold");
					check(helper, keeper.store().isEmpty(), "unchanneled stock keeper compressed");
					check(helper, helper.getBlockState(new BlockPos(4, 3, 1)).is(Blocks.WHEAT),
							"unchanneled harvesting plane broke crop");
					for (int i = 0; i < hogs.size(); i++) {
						CableBusBlockEntity.class.cast(TestCompat.at(helper, trunk[i / 4])).removePart(hogs.get(i));
					}
				})
				.thenWaitUntil(() -> {
					check(helper, imp.getMainNode().isActive() && exp.getMainNode().isActive()
							&& keeper.node().isActive() && plane.isActive(), "devices did not wake with channels");
					check(helper, ChestBlockEntity.class.cast(TestCompat.at(helper, impChest))
							.countItem(Items.IRON_INGOT) == 0, "import did not wake");
					check(helper, ChestBlockEntity.class.cast(TestCompat.at(helper, expChest))
							.countItem(Items.GOLD_INGOT) == 32, "export did not wake");
					check(helper, helper.getBlockState(new BlockPos(4, 3, 1)).isAir(), "plane did not wake");
				})
				.thenExecute(keeper::runRules)
				.thenWaitUntil(() -> {
					check(helper, !keeper.crafterBusy(), "still crafting");
					var inv = keeper.node().getGrid().getStorageService().getInventory().getAvailableStacks();
					long ironTotal = inv.get(IRON) + 9 * inv.get(IRON_BLOCK);
					check(helper, ironTotal == 220, "iron conservation failed across channel loss: " + ironTotal);
					check(helper, inv.get(AEItemKey.of(Items.WHEAT)) == 1, "wheat lost after channel restore");
				})
				.thenSucceed();
	}

	/**
	 * Real one-way neighbours: Rule Import facing insert-only Inscriber pulls nothing; Rule Export
	 * facing extract-only Furnace bottom extracts nothing; Rule Export + Regulator N=8 facing
	 * insert-only Inscriber stops at 8 without losing any gold.
	 */
	static void oneWayNeighboursConserveAll(GameTestHelper helper) {
		helper.setBlock(new BlockPos(0, 2, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 2, 1), AEBlocks.DRIVE.block());
		ItemStack cell = AEItems.ITEM_CELL_64K.stack();
		StorageCells.getCellInventory(cell, null).insert(GOLD, 32, Actionable.MODULATE, IActionSource.empty());
		StorageCells.getCellInventory(cell, null).insert(IRON, 32, Actionable.MODULATE, IActionSource.empty());
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 2, 1)))
				.getInternalInventory().setItemDirect(0, cell);

		BlockPos cablePos = new BlockPos(2, 2, 1);
		BlockPos impInscriberPos = new BlockPos(2, 1, 1);
		BlockPos expFurnacePos = new BlockPos(2, 3, 1);
		BlockPos expInscriberPos = new BlockPos(3, 2, 1);
		helper.setBlock(impInscriberPos, AEBlocks.INSCRIBER.block());
		TestCompat.lay(helper, impInscriberPos);
		helper.setBlock(expFurnacePos, Blocks.FURNACE);
		helper.setBlock(expInscriberPos, AEBlocks.INSCRIBER.block());
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RuleImportBusPart imp = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), Direction.DOWN,
				null, BusContent.importBus.get());
		RuleExportBusPart expFurnace = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), Direction.UP,
				null, BusContent.exportBus.get());
		RuleExportBusPart expInscriber = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos),
				Direction.EAST, null, BusContent.exportBus.get());

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					InscriberBlockEntity.class.cast(TestCompat.at(helper, impInscriberPos))
							.getInternalInventory().setItemDirect(2, new ItemStack(Items.GOLD_INGOT, 16));
					FurnaceBlockEntity.class.cast(TestCompat.at(helper, expFurnacePos))
							.setItem(2, new ItemStack(Items.IRON_INGOT, 10));
					imp.getUpgrades().addItems(BusNetwork.filterCard(true));
					expFurnace.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true)));
					expInscriber.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", true)));
					expInscriber.getUpgrades().addItems(RegulatorTests.regulator(1));
				})
				.thenWaitUntil(() -> check(helper,
						InscriberBlockEntity.class.cast(TestCompat.at(helper, expInscriberPos))
								.getInternalInventory().getStackInSlot(2).getCount() == 1,
						"export to insert-only inscriber did not get its one"))
				.thenIdle(40)
				.thenExecute(() -> {
					int impLeft = InscriberBlockEntity.class.cast(TestCompat.at(helper, impInscriberPos))
							.getInternalInventory().getStackInSlot(2).getCount();
					int expCount = InscriberBlockEntity.class.cast(TestCompat.at(helper, expInscriberPos))
							.getInternalInventory().getStackInSlot(2).getCount();
					int furnaceOut = FurnaceBlockEntity.class.cast(TestCompat.at(helper, expFurnacePos))
							.getItem(2).getCount();
					long netGold = BusNetwork.stored(helper, imp, GOLD);
					long netIron = BusNetwork.stored(helper, imp, IRON);
					check(helper, impLeft == 16, "import pulled from insert-only inscriber: left=" + impLeft);
					check(helper, expCount == 1 && netGold == 31,
							"export regulator mismatch on insert-only inscriber: inscriber=" + expCount + " net="
									+ netGold);
					check(helper, furnaceOut == 10 && netIron == 32 && !expFurnace.isHoldingBack(),
							"export into extract-only furnace bottom lost iron: furnace=" + furnaceOut + " net="
									+ netIron);
				})
				.thenSucceed();
	}

	private HardeningChannelTests() {
	}
}
