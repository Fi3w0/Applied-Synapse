package com.fiw.synapse.gametest;

import appeng.me.service.SecurityService;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.PriorityBounds;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.me.storage.NetworkStorage;

/** Hardening round 10: faulty SIMULATE/BoundedStorage clamping and mutual subnetwork loops. */
final class HardeningBusRound10Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/**
	 * Faulty SIMULATE over-reporting in Rule Import/Export Bus must never exceed the requested
	 * amount, and BoundedStorage must clamp faulty negative/over-reported storage returns.
	 */
	static void busSimulateAndBoundedClamping(GameTestHelper helper) {
		IEnergySource power = (amount, mode, multiplier) -> amount;
		IActionSource src = IActionSource.empty();

		long[] sourceCount = { 64 };
		MEStorage overSimSource = new MEStorage() {
			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
				if (mode == Actionable.SIMULATE) {
					return amount + 50;
				}
				long take = Math.min(amount, sourceCount[0]);
				sourceCount[0] -= take;
				return take;
			}

			@Override
			public Component getDescription() {
				return Component.literal("over-sim-source");
			}
		};
		long[] sinkCount = { 0 };
		MEStorage sink = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				if (mode == Actionable.MODULATE) {
					sinkCount[0] += amount;
				}
				return amount;
			}

			@Override
			public Component getDescription() {
				return Component.literal("sink");
			}
		};
		KeyCounter held = new KeyCounter();
		long imported = RuleImportBusPart.pull(overSimSource, sink, power, IRON, 8, src, held::add);
		check(helper, imported == 8 && sourceCount[0] == 56 && sinkCount[0] == 8 && held.isEmpty(),
				"over-reporting SIMULATE bypassed import cap: imported=" + imported + " left=" + sourceCount[0]);

		long[] netCount = { 64 };
		MEStorage normalNet = new MEStorage() {
			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
				long take = Math.min(amount, netCount[0]);
				if (mode == Actionable.MODULATE) {
					netCount[0] -= take;
				}
				return take;
			}

			@Override
			public Component getDescription() {
				return Component.literal("net");
			}
		};
		long[] outCount = { 0 };
		MEStorage overSimOut = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				if (mode == Actionable.SIMULATE) {
					return amount + 50;
				}
				outCount[0] += amount;
				return amount;
			}

			@Override
			public Component getDescription() {
				return Component.literal("over-sim-out");
			}
		};
		long exported = RuleExportBusPart.push(normalNet, normalNet, overSimOut, power, IRON, 8, src, held::add);
		check(helper, exported == 8 && netCount[0] == 56 && outCount[0] == 8 && held.isEmpty(),
				"over-reporting SIMULATE bypassed export cap: exported=" + exported + " left=" + netCount[0]);

		NetworkStorage rawNet = new NetworkStorage(new SecurityService(null));
		MEStorage negStorage = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				return -10;
			}

			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
				return -10;
			}

			@Override
			public Component getDescription() {
				return Component.literal("neg-storage");
			}
		};
		long[] backupCount = { 0 };
		MEStorage backup = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				if (mode == Actionable.MODULATE) {
					backupCount[0] += amount;
				}
				return amount;
			}

			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
				long take = Math.min(amount, backupCount[0]);
				if (mode == Actionable.MODULATE) {
					backupCount[0] -= take;
				}
				return take;
			}

			@Override
			public Component getDescription() {
				return Component.literal("backup");
			}
		};
		rawNet.mount(10, negStorage);
		rawNet.mount(5, backup);
		MEStorage boundedIn = PriorityBounds.bounded(rawNet, 0, true);
		long ins = boundedIn.insert(IRON, 10, Actionable.MODULATE, src);
		check(helper, ins == 10 && backupCount[0] == 10,
				"BoundedStorage duplicated on negative insert: ins=" + ins + " backup=" + backupCount[0]);
		backupCount[0] = 30;
		MEStorage boundedOut = PriorityBounds.bounded(rawNet, 10, false);
		long ext = boundedOut.extract(IRON, 10, Actionable.MODULATE, src);
		check(helper, ext == 10 && backupCount[0] == 20,
				"BoundedStorage over-extracted on negative extract: ext=" + ext + " backup=" + backupCount[0]);
		helper.succeed();
	}

	/**
	 * Two networks mutually linked via Rule Storage Bus -> ME Interface, with a Regulator Card
	 * and a priority-bounded Rule Import Bus on Network A (bound >= 10, Drive at priority 0):
	 * must never recurse infinitely or bypass Network A's priority bound through Network B.
	 */
	static void mutualStorageBusLoopRespectsBound(GameTestHelper helper) {
		// Network A (blue cable): energy, drive (prio 0), ME Interface A, Rule Storage Bus A (prio 10,
		// facing ME Interface B), Rule Import Bus A (bound >= 10, facing chest).
		helper.setBlock(new BlockPos(0, 1, 0), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 0), AEBlocks.DRIVE.block());
		DriveBlockEntity driveA = DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 0)));
		driveA.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		driveA.setPriority(0);
		BlockPos cableA1 = new BlockPos(2, 1, 0);
		BlockPos cableA2 = new BlockPos(2, 1, 1);
		BlockPos ifaceA = new BlockPos(2, 1, 2);
		BlockPos chestA = new BlockPos(2, 2, 0);
		helper.setBlock(ifaceA, AEBlocks.INTERFACE.block());
		helper.setBlock(chestA, Blocks.CHEST);
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cableA1), null, null,
				AEParts.GLASS_CABLE.item(AEColor.BLUE));
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cableA2), null, null,
				AEParts.GLASS_CABLE.item(AEColor.BLUE));
		RuleImportBusPart impA = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cableA1), Direction.UP,
				null, BusContent.importBus.get());
		RuleStorageBusPart storageA = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cableA2), Direction.EAST,
				null, BusContent.storageBus.get());

		// Network B (red cable, no drive): energy, ME Interface B (at x=3, z=1), Rule Storage Bus B
		// (at x=3, z=2, facing WEST toward ME Interface A).
		BlockPos ifaceB = new BlockPos(3, 1, 1);
		BlockPos cableB = new BlockPos(3, 1, 2);
		helper.setBlock(ifaceB, AEBlocks.INTERFACE.block());
		helper.setBlock(new BlockPos(4, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cableB), null, null,
				AEParts.GLASS_CABLE.item(AEColor.RED));
		RuleStorageBusPart storageB = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cableB), Direction.WEST,
				null, BusContent.storageBus.get());
		check(helper, impA != null && storageA != null && storageB != null, "loop parts not placed");

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					storageA.getUpgrades().addItems(BusNetwork.filterCard(true));
					storageA.getUpgrades().addItems(RegulatorTests.regulator(16));
					storageA.setPriority(10);
					storageB.getUpgrades().addItems(BusNetwork.filterCard(true));
					storageB.setPriority(10);
					impA.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true)));
					impA.setPriority(10);
					impA.setBoundEnabled(true);
					ChestBlockEntity.class.cast(TestCompat.at(helper, chestA))
							.setItem(0, new ItemStack(Items.IRON_INGOT, 10));
				})
				.thenIdle(50)
				.thenExecute(() -> {
					int inChest = ChestBlockEntity.class.cast(TestCompat.at(helper, chestA)).countItem(Items.IRON_INGOT);
					var cell = StorageCells.getCellInventory(driveA.getInternalInventory().getStackInSlot(0), null);
					long onDriveA = cell == null ? -1 : cell.getAvailableStacks().get(IRON);
					check(helper, inChest == 10 && onDriveA == 0,
							"mutual loop bypassed priority bound: inChest=" + inChest + " onDriveA=" + onDriveA);
				})
				.thenSucceed();
	}

	private HardeningBusRound10Tests() {
	}
}
