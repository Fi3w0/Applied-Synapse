package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.me.storage.NetworkStorage;

/**
 * Edge cases for item loss and duplication: held-back delivery and saving, drop/clear lifecycle,
 * part removed mid-operation, nearly full 63-type cell, no/low power, and furnace output slots.
 */
final class EdgeTransferTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);

	/**
	 * Held-back items on an Import Bus with a priority bound must never leak below the bound,
	 * and delivering them must mark the bus's chunk unsaved so a reload cannot duplicate them.
	 */
	static void heldBackRespectsBoundAndMarksDirty(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		BlockPos highDrivePos = new BlockPos(2, 1, 0);
		helper.setBlock(highDrivePos, AEBlocks.DRIVE.block());
		DriveBlockEntity highDrive = DriveBlockEntity.class.cast(TestCompat.at(helper, highDrivePos));
		highDrive.setPriority(5);
		FiniteNet inMemoryHigh = new FiniteNet();
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.setPriority(5);
					bus.setBoundEnabled(true);
					bus.holdBack(IRON, 54);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, BusNetwork.stored(helper, bus, IRON) == 0,
							"held-back iron leaked below priority bound: " + BusNetwork.stored(helper, bus, IRON));
					// Reset chunk dirty flag, then mount an in-memory storage at priority 10 that
					// touches no BlockEntity, so only bus.getHost().markForSave() can dirty the chunk.
					helper.getLevel().getChunkAt(helper.absolutePos(BusNetwork.BUS)).setUnsaved(false);
					((NetworkStorage) BusNetwork.grid(helper, bus).getStorageService().getInventory())
							.mount(10, inMemoryHigh);
				})
				.thenWaitUntil(() -> check(helper, inMemoryHigh.count == 54,
						"held-back iron did not deliver to priority 10: " + inMemoryHigh.count))
				.thenExecute(() -> {
					boolean busChunkDirty = helper.getLevel().getChunkAt(helper.absolutePos(BusNetwork.BUS))
							.isUnsaved();
					check(helper, busChunkDirty, "bus chunk was not marked unsaved after held-back delivery");
				})
				.thenSucceed();
	}

	/** Previewing drops must not void held-back items, and clearContent must clear them. */
	static void heldBackDropsAndClear(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)))
							.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					bus.holdBack(IRON, 54);

					List<ItemStack> preview = new ArrayList<>();
					bus.addAdditionalDrops(preview, false);
					check(helper, countItem(preview, Items.IRON_INGOT) == 54, "preview drops wrong: " + preview);

					List<ItemStack> second = new ArrayList<>();
					bus.addAdditionalDrops(second, true);
					check(helper, countItem(second, Items.IRON_INGOT) == 54,
							"addAdditionalDrops voided heldBack on first call: " + second);

					bus.clearContent();
					List<ItemStack> afterClear = new ArrayList<>();
					bus.addAdditionalDrops(afterClear, false);
					check(helper, countItem(afterClear, Items.IRON_INGOT) == 0,
							"clearContent did not clear heldBack: " + afterClear);
				})
				.thenSucceed();
	}

	/** Removing the bus mid-operation must drop unreturnable items into the world instead of voiding them. */
	static void partRemovedMidOperationDropsRemainder(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					IEnergySource power = (amount, mode, multiplier) -> amount;
					MEStorage removingSource = new MEStorage() {
						long count = 64;

						@Override
						public long extract(AEKey what, long amount, Actionable mode, IActionSource src) {
							long taken = Math.min(amount, count);
							if (mode == Actionable.MODULATE) {
								count -= taken;
								bus.getHost().removePart(bus);
							}
							return taken;
						}

						@Override
						public Component getDescription() {
							return Component.literal("removing-source");
						}
					};
					MEStorage shortNet = new MEStorage() {
						@Override
						public long insert(AEKey what, long amount, Actionable mode, IActionSource src) {
							return mode == Actionable.SIMULATE ? amount : Math.min(amount, 10);
						}

						@Override
						public Component getDescription() {
							return Component.literal("short-net");
						}
					};
					long stored = RuleImportBusPart.pull(removingSource, shortNet, power, IRON, 64,
							IActionSource.empty(), bus::holdBack);
					check(helper, stored == 10, "expected 10 stored, got " + stored);
				})
				.thenIdle(1)
				.thenExecute(() -> {
					int dropped = helper.getEntities(EntityType.ITEM, BusNetwork.BUS, 3).stream()
							.map(entity -> entity.getItem())
							.filter(stack -> stack.is(Items.IRON_INGOT))
							.mapToInt(ItemStack::getCount)
							.sum();
					check(helper, dropped == 54, "expected 54 iron dropped after mid-op removal, found " + dropped);
				})
				.thenSucceed();
	}

	/**
	 * A real 1k cell filled to 63 types and almost full bytes: importing iron (existing type)
	 * and gold (64th type) must take only what fits in the cell with zero loss or duplication.
	 */
	static void nearlyFullCellNeverLosesOrDupes(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		ItemStack cellStack = AEItems.ITEM_CELL_1K.stack();
		var cell = StorageCells.getCellInventory(cellStack, null);
		check(helper, cell != null, "1k cell missing");
		// Fill 62 distinct types (skipping iron and gold) plus iron up to 20 items short of full.
		int types = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			if (item == Items.AIR || item == Items.IRON_INGOT || item == Items.GOLD_INGOT) {
				continue;
			}
			if (cell.insert(AEItemKey.of(item), 1, Actionable.MODULATE, IActionSource.empty()) == 1) {
				types++;
				if (types == 62) {
					break;
				}
			}
		}
		long maxIron = cell.insert(IRON, 100_000, Actionable.SIMULATE, IActionSource.empty());
		check(helper, maxIron > 30, "cell room too small: " + maxIron);
		long initialIron = maxIron - 20;
		cell.insert(IRON, initialIron, Actionable.MODULATE, IActionSource.empty());
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, cellStack);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 64));
					BusNetwork.chest(helper).setItem(1, new ItemStack(Items.GOLD_INGOT, 64));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 44,
						"expected 44 iron left in chest, got " + BusNetwork.inChest(helper, Items.IRON_INGOT)))
				.thenIdle(30)
				.thenExecute(() -> {
					long totalIron = BusNetwork.stored(helper, bus, IRON) + BusNetwork.inChest(helper, Items.IRON_INGOT);
					check(helper, totalIron == initialIron + 64, "iron mismatch: " + totalIron);
					check(helper, BusNetwork.inChest(helper, Items.GOLD_INGOT) == 64,
							"64th type gold lost: " + BusNetwork.inChest(helper, Items.GOLD_INGOT));
					check(helper, BusNetwork.stored(helper, bus, GOLD) == 0, "64th type gold entered full cell");
				})
				.thenSucceed();
	}

	/** With zero power no Rule bus moves or mounts anything; with finite low power no item is lost. */
	static void noPowerAndLowPowerSafe(GameTestHelper helper) {
		// Unpowered network (empty AE2 energy cell instead of creative cell).
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		ItemStack cellStack = AEItems.ITEM_CELL_64K.stack();
		StorageCells.getCellInventory(cellStack, null).insert(GOLD, 32, Actionable.MODULATE, IActionSource.empty());
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, cellStack);
		helper.setBlock(BusNetwork.CHEST, Blocks.CHEST);
		BlockPos busPos = helper.absolutePos(BusNetwork.BUS);
		PartHelper.setPart(helper.getLevel(), busPos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RuleImportBusPart imp = PartHelper.setPart(helper.getLevel(), busPos, Direction.EAST, null,
				BusContent.importBus.get());
		BlockPos expChestPos = new BlockPos(2, 1, 2);
		helper.setBlock(expChestPos, Blocks.CHEST);
		RuleExportBusPart exp = PartHelper.setPart(helper.getLevel(), busPos, Direction.SOUTH, null,
				BusContent.exportBus.get());
		BlockPos stoChestPos = new BlockPos(2, 1, 0);
		helper.setBlock(stoChestPos, Blocks.CHEST);
		RuleStorageBusPart sto = PartHelper.setPart(helper.getLevel(), busPos, Direction.NORTH, null,
				BusContent.storageBus.get());

		// Also check finite low-power pull directly: 0 AE moves 0, 5 AE moves <= 5 with zero loss.
		FiniteEnergy zeroPower = new FiniteEnergy(0);
		FiniteSource src0 = new FiniteSource(64);
		FiniteNet net0 = new FiniteNet();
		long moved0 = RuleImportBusPart.pull(src0, net0, zeroPower, IRON, 64, IActionSource.empty(), (k, a) -> {
			throw new AssertionError("zero power held back " + a);
		});
		check(helper, moved0 == 0 && src0.count == 64 && net0.count == 0, "zero power moved items");

		FiniteEnergy lowPower = new FiniteEnergy(5.0);
		FiniteSource src5 = new FiniteSource(64);
		FiniteNet net5 = new FiniteNet();
		long[] held5 = { 0 };
		long moved5 = RuleImportBusPart.pull(src5, net5, lowPower, IRON, 64, IActionSource.empty(),
				(k, a) -> held5[0] += a);
		check(helper, moved5 > 0 && moved5 <= 5, "low power moved unexpected amount: " + moved5);
		check(helper, src5.count + net5.count + held5[0] == 64, "low power lost or duped items");

		helper.startSequence()
				.thenIdle(20)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 20));
					imp.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					exp.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					sto.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
				})
				.thenIdle(50)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 20, "unpowered import moved iron");
					check(helper, net.minecraft.world.level.block.entity.BaseContainerBlockEntity.class.cast(TestCompat.at(helper, expChestPos))
							.isEmpty(), "unpowered export moved gold");
					// Restore power and verify the buses wake up and move items cleanly.
					helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0,
						"import did not wake after power restored"))
				.thenSucceed();
	}

	/** Real vanilla Furnace bottom face (output slot refuses inserts): imports output only, leaves fuel. */
	static void furnaceOutputSlotImport(GameTestHelper helper) {
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		BlockPos busPos = helper.absolutePos(BusNetwork.BUS);
		BlockPos furnacePos = new BlockPos(2, 2, 1);
		helper.setBlock(furnacePos, Blocks.FURNACE);
		PartHelper.setPart(helper.getLevel(), busPos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RuleImportBusPart bus = PartHelper.setPart(helper.getLevel(), busPos, Direction.UP, null,
				BusContent.importBus.get());
		check(helper, bus != null, "bus not placed");
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					FurnaceBlockEntity furnace = FurnaceBlockEntity.class.cast(TestCompat.at(helper, furnacePos));
					furnace.setItem(1, new ItemStack(Items.COAL, 10));
					furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 32));
					bus.getUpgrades().addItems(BusNetwork.filterCard(true));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, IRON) == 32,
						"furnace output not imported: " + BusNetwork.stored(helper, bus, IRON)))
				.thenIdle(20)
				.thenExecute(() -> {
					FurnaceBlockEntity furnace = FurnaceBlockEntity.class.cast(TestCompat.at(helper, furnacePos));
					check(helper, furnace.getItem(1).getCount() == 10, "coal fuel was pulled from bottom");
					check(helper, furnace.getItem(2).isEmpty(), "output slot not empty");
				})
				.thenSucceed();
	}

	private static int countItem(List<ItemStack> stacks, Item item) {
		return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	private static final class FiniteEnergy implements IEnergySource {
		double stored;

		FiniteEnergy(double stored) {
			this.stored = stored;
		}

		@Override
		public double extractAEPower(double amt, Actionable mode, PowerMultiplier usePowerMultiplier) {
			double take = Math.min(amt, stored);
			if (mode == Actionable.MODULATE) {
				stored -= take;
			}
			return take;
		}
	}

	private static final class FiniteSource implements MEStorage {
		long count;

		FiniteSource(long count) {
			this.count = count;
		}

		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			long take = Math.min(amount, count);
			if (mode == Actionable.MODULATE) {
				count -= take;
			}
			return take;
		}

		@Override
		public Component getDescription() {
			return Component.literal("finite-source");
		}
	}

	private static final class FiniteNet implements MEStorage {
		long count;

		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (mode == Actionable.MODULATE) {
				count += amount;
			}
			return amount;
		}

		@Override
		public Component getDescription() {
			return Component.literal("finite-net");
		}
	}

	private EdgeTransferTests() {
	}
}
