package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.TestCompat.MB;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.util.Platform;

/** Hardening round 2: stale storage targets, double chests, and insert-only Regulator caps. */
final class HardeningStorageTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEItemKey EMERALD = AEItemKey.of(Items.EMERALD);
	private static final AEFluidKey WATER = AEFluidKey.of(Fluids.WATER);

	/**
	 * When the faced chest's chunk stops ticking (chunk unload) or its BlockEntity is removed
	 * silently, the Rule Storage Bus must immediately stop reading/writing the stale target so
	 * nothing is lost or duped, and re-mount cleanly when the chunk ticks again. Expanding a
	 * single chest into a double chest must also refresh the wrapper.
	 */
	static void storageBusRemovedBeAndDoubleChest(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int cx = 300;
		int cz = 300;
		while (level.getChunkSource().hasChunk(cx - 1, cz) || level.getChunkSource().hasChunk(cx, cz)
				|| level.getChunkSource().hasChunk(cx + 1, cz) || level.getChunkSource().hasChunk(cx + 2, cz)) {
			cx += 8;
		}
		// Ticket A (radius 1) keeps (cx, cz) at level 32 (block-ticking) and (cx + 1, cz) at level 33
		// (border, non-ticking) unless Ticket B is active.
		ChunkPos busAnchor = new ChunkPos(cx, cz);
		ChunkPos chestAnchor = new ChunkPos(cx + 1, cz);
		level.getChunkSource().addRegionTicket(TicketType.FORCED, busAnchor, 1, busAnchor);
		level.getChunkSource().addRegionTicket(TicketType.FORCED, chestAnchor, 1, chestAnchor);
		level.getChunk(cx, cz);
		level.getChunk(cx + 1, cz);

		int edgeMaxX = (cx << 4) + 15;
		int baseY = 64;
		int baseZ = (cz << 4) + 8;
		BlockPos busPos = new BlockPos(edgeMaxX, baseY, baseZ);
		BlockPos chestPos = busPos.east();
		BlockPos drivePos = busPos.west();
		BlockPos energyPos = drivePos.west();
		level.setBlock(energyPos, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(drivePos, AEBlocks.DRIVE.block().defaultBlockState(), Block.UPDATE_ALL);
		DriveBlockEntity drive = (DriveBlockEntity) level.getBlockEntity(drivePos);
		drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState()
				.setValue(ChestBlock.FACING, Direction.EAST)
				.setValue(ChestBlock.TYPE, ChestType.SINGLE), Block.UPDATE_ALL);
		PartHelper.setPart(level, busPos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RuleStorageBusPart bus = PartHelper.setPart(level, busPos, Direction.EAST, null, BusContent.storageBus.get());
		check(helper, bus != null, "edge storage bus not placed");

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					((ChestBlockEntity) level.getBlockEntity(chestPos)).setItem(0, new ItemStack(Items.GOLD_INGOT, 10));
					bus.getUpgrades().addItems(BusNetwork.filterCard(true));
					bus.setPriority(1);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, GOLD) == 10, "gold not mounted"))
				.thenExecute(() -> level.getChunkSource().removeRegionTicket(TicketType.FORCED, chestAnchor, 1, chestAnchor))
				.thenWaitUntil(() -> check(helper, !Platform.areBlockEntitiesTicking(level, chestPos),
						"chest chunk still ticking"))
				.thenExecute(() -> {
					// Neighbour chunk stopped ticking: bus must neither extract gold nor swallow iron.
					MEStorage net = BusNetwork.grid(helper, bus).getStorageService().getInventory();
					long taken = net.extract(GOLD, 10, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 0, "extracted " + taken + " gold from non-ticking chunk");
					BusNetwork.insert(helper, bus, IRON, 20);
					var cell = StorageCells.getCellInventory(drive.getInternalInventory().getStackInSlot(0), null);
					long onDrive = cell == null ? -1 : cell.getAvailableStacks().get(IRON);
					check(helper, onDrive == 20, "iron lost into non-ticking chunk; drive has " + onDrive);
					// Bring chest chunk back into ticking range: bus must remount and see all 10 gold.
					level.getChunkSource().addRegionTicket(TicketType.FORCED, chestAnchor, 1, chestAnchor);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, GOLD) == 10,
						"gold did not remount after chunk ticked again: " + BusNetwork.stored(helper, bus, GOLD)))
				.thenExecute(() -> {
					// Also verify single chest -> double chest expansion refreshes the capability wrapper
					// (matching vanilla placement order: second half placed first, then chestPos turns LEFT).
					BlockPos second = chestPos.south();
					level.setBlock(second, Blocks.CHEST.defaultBlockState()
							.setValue(ChestBlock.FACING, Direction.EAST)
							.setValue(ChestBlock.TYPE, ChestType.RIGHT), Block.UPDATE_ALL);
					level.setBlock(chestPos, Blocks.CHEST.defaultBlockState()
							.setValue(ChestBlock.FACING, Direction.EAST)
							.setValue(ChestBlock.TYPE, ChestType.LEFT), Block.UPDATE_ALL);
					((ChestBlockEntity) level.getBlockEntity(second)).setItem(0, new ItemStack(Items.EMERALD, 12));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, EMERALD) == 12,
						"double chest second half not seen: " + BusNetwork.stored(helper, bus, EMERALD)))
				.thenExecute(() -> {
					// Silent BlockEntity.setRemoved() without neighbor update must also block immediately.
					level.getBlockEntity(chestPos).setRemoved();
					MEStorage net = BusNetwork.grid(helper, bus).getStorageService().getInventory();
					long taken = net.extract(EMERALD, 12, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 0, "extracted " + taken + " emerald from removed BlockEntity");
					level.removeBlock(chestPos.south(), false);
					level.removeBlock(chestPos, false);
					level.removeBlock(busPos, false);
					level.removeBlock(drivePos, false);
					level.removeBlock(energyPos, false);
					level.getChunkSource().removeRegionTicket(TicketType.FORCED, chestAnchor, 1, chestAnchor);
					level.getChunkSource().removeRegionTicket(TicketType.FORCED, busAnchor, 1, busAnchor);
				})
				.thenSucceed();
	}

	/**
	 * A Rule Storage Bus with a Regulator Card (N=8) facing an insert-only neighbour (AE2 Inscriber
	 * middle input slot, which accepts gold ingots but refuses external extraction) must still count
	 * items already inside and cap inserts at 8 instead of dumping all 20.
	 */
	static void storageBusInsertOnlyRegulatorCapsAtN(GameTestHelper helper) {
		helper.setBlock(new BlockPos(0, 2, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 2, 1), AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 2, 1)))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		BlockPos inscriberPos = new BlockPos(2, 1, 1);
		BlockPos cablePos = new BlockPos(2, 2, 1);
		helper.setBlock(inscriberPos, AEBlocks.INSCRIBER.block());
		TestCompat.lay(helper, inscriberPos);
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RuleStorageBusPart bus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), Direction.DOWN,
				null, BusContent.storageBus.get());
		check(helper, bus != null, "storage bus not placed");

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(1));
					bus.setPriority(1);
				})
				.thenIdle(20)
				.thenExecute(() -> {
					// Insert in two batches: first 5, then 15. The inscriber of this AE2 version has room for one.
					BusNetwork.insert(helper, bus, GOLD, 5);
					BusNetwork.insert(helper, bus, GOLD, 15);
					InscriberBlockEntity inscriber = InscriberBlockEntity.class.cast(TestCompat.at(helper, inscriberPos));
					int inInscriber = inscriber.getInternalInventory().getStackInSlot(2).getCount();
					check(helper, inInscriber == 1, "inscriber got " + inInscriber + " gold, expected 1");
					DriveBlockEntity drive = DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 2, 1)));
					var cell = StorageCells.getCellInventory(drive.getInternalInventory().getStackInSlot(0), null);
					long onDrive = cell == null ? -1 : cell.getAvailableStacks().get(GOLD);
					check(helper, onDrive == 19, "drive got " + onDrive + " gold, expected 19");
					// Extractable-only listing must still hide the un-extractable inscriber input slot.
					long taken = BusNetwork.grid(helper, bus).getStorageService().getInventory()
							.extract(GOLD, 64, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 19 && inscriber.getInternalInventory().getStackInSlot(2).getCount() == 1,
							"extract changed inscriber or lost items: taken=" + taken + " inscriber="
									+ inscriber.getInternalInventory().getStackInSlot(2).getCount());
				})
				.thenSucceed();
	}

	/**
	 * A Stock Keeper sitting on the border of an unloaded/non-ticking chunk must never load that
	 * chunk or export into a non-ticking border chunk, and must keep every unit without loss.
	 */
	static void stockKeeperExportNeverLoadsUnloadedChunk(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int cx = 200;
		int cz = 200;
		while (level.getChunkSource().hasChunk(cx, cz) || level.getChunkSource().hasChunk(cx + 1, cz)
				|| level.getChunkSource().hasChunk(cx + 2, cz) || level.getChunkSource().hasChunk(cx + 3, cz)) {
			cx += 8;
		}
		ChunkPos anchor = new ChunkPos(cx, cz);
		level.getChunkSource().addRegionTicket(TicketType.FORCED, anchor, 1, anchor);
		level.getChunk(cx, cz);
		int edgeChunkX = cx;
		while (level.getChunkSource().hasChunk(edgeChunkX + 1, cz)) {
			edgeChunkX++;
		}
		int unloadedChunkX = edgeChunkX + 1;
		int baseY = 64;
		int baseZ = (cz << 4) + 8;
		int unloadedEdgeMaxX = (edgeChunkX << 4) + 15;
		check(helper, !level.getChunkSource().hasChunk(unloadedChunkX, cz), "neighbour chunk already loaded");

		// Direct check: exporting from the loaded rim next to unloadedChunkX must never load unloadedChunkX.
		long exportedItems = StockContent.exporter.export(level, new BlockPos(unloadedEdgeMaxX, baseY, baseZ),
				IRON, 16, Actionable.MODULATE);
		long exportedFluids = StockContent.exporter.export(level, new BlockPos(unloadedEdgeMaxX, baseY, baseZ),
				WATER, 2_000 * MB, Actionable.MODULATE);
		boolean loadedByExport = level.getChunkSource().hasChunk(unloadedChunkX, cz);

		// End-to-end check: Stock Keeper on the eastern rim of ticking chunk (cx, cz) facing a chest in
		// non-ticking border chunk (cx + 1, cz) must skip the non-ticking neighbour and keep all stock.
		int tickingMaxX = (cx << 4) + 15;
		int silent = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
		BlockPos keeperPos = new BlockPos(tickingMaxX, baseY, baseZ);
		BlockPos borderChestPos = keeperPos.east();
		BlockPos drivePos = keeperPos.west();
		BlockPos energyPos = drivePos.west();
		level.setBlock(borderChestPos, Blocks.CHEST.defaultBlockState(), silent);
		level.setBlock(energyPos, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState(), silent);
		level.setBlock(drivePos, AEBlocks.DRIVE.block().defaultBlockState(), silent);
		level.setBlock(keeperPos, StockContent.block.get().defaultBlockState(), silent);
		DriveBlockEntity drive = (DriveBlockEntity) level.getBlockEntity(drivePos);
		drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		drive.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_64K.stack());
		StockKeeperBlockEntity keeper = (StockKeeperBlockEntity) level.getBlockEntity(keeperPos);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					var grid = keeper.node().getGrid();
					check(helper, grid != null && keeper.node().isActive(), "edge keeper not active");
					check(helper, !Platform.areBlockEntitiesTicking(level, borderChestPos),
							"border chest unexpectedly ticking");
					var inv = grid.getStorageService().getInventory();
					IActionSource src = IActionSource.ofMachine(keeper);
					inv.insert(IRON, 200, Actionable.MODULATE, src);
					inv.insert(WATER, 40_000 * MB, Actionable.MODULATE, src);
					keeper.setRuleKey(0, IRON);
					keeper.setRuleTarget(0, 10);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(50));
					keeper.setRuleKey(1, WATER);
					keeper.setRuleTarget(1, 10);
					keeper.setRuleOptions(1, RuleOptions.NONE.withMax(28));
					keeper.runRules();

					int inBorderChest = ((ChestBlockEntity) level.getBlockEntity(borderChestPos))
							.countItem(Items.IRON_INGOT);
					long ironTotal = inv.getAvailableStacks().get(IRON)
							+ 9 * inv.getAvailableStacks().get(AEItemKey.of(Items.IRON_BLOCK))
							// The 9 ingots of a compression that just started are inside the block.
							+ (keeper.crafterBusy() ? 9 : 0);
					long waterTotal = inv.getAvailableStacks().get(WATER);
					level.removeBlock(borderChestPos, false);
					level.removeBlock(keeperPos, false);
					level.removeBlock(drivePos, false);
					level.removeBlock(energyPos, false);
					level.getChunkSource().removeRegionTicket(TicketType.FORCED, anchor, 1, anchor);

					check(helper, !loadedByExport && exportedItems == 0 && exportedFluids == 0,
							"Stock Keeper exporter loaded unloaded chunk (" + unloadedChunkX + ", " + cz + ")");
					check(helper, inBorderChest == 0,
							"Stock Keeper exported " + inBorderChest + " items into non-ticking border chunk");
					check(helper, ironTotal == 200, "iron lost on edge export: " + ironTotal);
					check(helper, waterTotal == 40_000 * MB, "water lost on edge export: " + waterTotal);
				})
				.thenSucceed();
	}

	private HardeningStorageTests() {
	}
}
