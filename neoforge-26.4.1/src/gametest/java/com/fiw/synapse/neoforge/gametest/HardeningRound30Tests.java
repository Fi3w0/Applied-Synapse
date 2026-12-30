package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.Refusals;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.ring.AimPayload.Kind;
import com.fiw.synapse.ring.AimReader;
import com.fiw.synapse.stock.DecompressionData;
import com.fiw.synapse.stock.DecompressionPattern;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;

/** Hardening round 30: devices that cannot do their work right now must not keep trying at full cost. */
final class HardeningRound30Tests {
	private static final int TYPES = 300;
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey IRON_BLOCK = AEItemKey.of(Items.IRON_BLOCK);

	/** A bus facing a full chest does not offer it the whole network each time, and sees room at once. */
	static void exportBusFullChest(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		var cells = helper.getBlockEntity(new BlockPos(1, 1, 1), DriveBlockEntity.class).getInternalInventory();
		for (int slot = 1; slot < cells.size(); slot++) {
			cells.setItemDirect(slot, AEItems.ITEM_CELL_64K.stack());
		}
		fillChest(helper);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					store(helper, bus);
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.MOD, "minecraft", true)));
					long bytes = PerfMeter.bytes(() -> bus.tickingRequest(bus.getGridNode(), 5));
					check(helper, bytes < 60_000, "an operation on a full chest allocates " + bytes + " bytes");
					BusNetwork.chest(helper).setItem(0, ItemStack.EMPTY);
					bus.tickingRequest(bus.getGridNode(), 5);
					check(helper, !BusNetwork.chest(helper).getItem(0).isEmpty(), "the free slot was not seen");
				})
				.thenSucceed();
	}

	/** A refusal is forgotten when the contents change, and after a while in any case. */
	static void refusalsAreForgotten(GameTestHelper helper) {
		Refusals refusals = new Refusals();
		Listed target = new Listed();
		target.amount = 5;
		refusals.begin(List.of(target), 1000, true);
		refusals.add(IRON, List.of(target));
		refusals.begin(List.of(target), 1000 + Refusals.MAX_AGE - 1, true);
		check(helper, refusals.contains(IRON), "forgotten with nothing changed");
		check(helper, refusals.begin(List.of(target), 1000 + Refusals.MAX_AGE, true).get(IRON_BLOCK) == 5, "wrong contents");
		check(helper, !refusals.contains(IRON), "a refusal outlived its time");
		refusals.add(IRON, List.of(target));
		target.amount = 4;
		check(helper, refusals.begin(List.of(target), 1000 + Refusals.MAX_AGE, true).get(IRON_BLOCK) == 4, "old contents");
		check(helper, !refusals.contains(IRON), "a refusal outlived a change of the contents");
		helper.succeed();
	}

	/** A bus that may take nothing of what is there does not try to pull it from each slot. */
	static void importBusNothingAllowed(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		fillChest(helper);
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:diamond", true)));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.grid(helper, bus);
					long bytes = PerfMeter.bytes(() -> bus.tickingRequest(bus.getGridNode(), 5));
					check(helper, bytes < 10_000, "a look at a chest with nothing to take allocates " + bytes + " bytes");
					check(helper, BusNetwork.inChest(helper, Items.COBBLESTONE) == 27 * 64, "the bus took a denied item");
				})
				.thenSucceed();
	}

	/** What a Stock Keeper unpacked and cannot store waits without knocking on every tick, and goes in later. */
	static void keeperFullNetworkWaits(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		helper.getBlockEntity(new BlockPos(1, 1, 1), DriveBlockEntity.class).getInternalInventory()
				.setItemDirect(0, ItemStack.EMPTY);
		Knocks storage = new Knocks();
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					StockKeeperTests.grid(helper, keeper).getStorageService().addGlobalStorageProvider(storage.provider());
					keeper.setRuleItem(0, IRON);
					check(helper, keeper.pushPattern(DecompressionPattern.of(new DecompressionData(IRON, IRON_BLOCK, 9)),
							new KeyCounter[] { new KeyCounter() }), "pushPattern refused");
				})
				.thenWaitUntil(() -> check(helper, storage.tries > 0, "nothing was unpacked yet"))
				.thenExecute(() -> storage.tries = 0)
				.thenIdle(60)
				.thenExecute(() -> {
					check(helper, storage.tries > 0 && storage.tries <= 4,
							"a full network was offered the same items " + storage.tries + " times in 60 ticks");
					storage.open = true;
				})
				.thenIdle(25)
				.thenExecute(() -> check(helper, storage.held == 9, "delivered " + storage.held + " of 9 once there was room"))
				.thenSucceed();
	}

	/** Looking at a log a plane fells walks the tree once, not four times a second, and notices a lost crown. */
	static void aimAtTree(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 3), Direction.EAST, true);
		BlockPos log = new BlockPos(2, 2, 3);
		var leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		helper.setBlock(log.below(), Blocks.DIRT);
		for (int y = 0; y < 5; y++) {
			helper.setBlock(log.above(y), Blocks.OAK_LOG);
		}
		for (int y = 3; y < 5; y++) {
			for (Direction side : Direction.Plane.HORIZONTAL) {
				helper.setBlock(log.above(y).relative(side), leaves);
			}
		}
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos at = helper.absolutePos(log);
		player.setPos(at.getX() + 2.5, at.getY(), at.getZ() + 0.5);
		player.lookAt(EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(at));
		player.setYHeadRot(player.getYRot());
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					// Busy with a module only while it is looked at, so the plane does not fell the tree first.
					IGrid grid = rig.plane.getMainNode().getGrid();
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					check(helper, AimReader.read(player, grid).kind() == Kind.HARVEST, "the log is not marked");
					long bytes = PerfMeter.bytes(() -> AimReader.read(player, grid));
					check(helper, bytes < 4_000, "looking at the same log again allocates " + bytes + " bytes");
					for (int y = 3; y < 5; y++) {
						for (Direction side : Direction.Plane.HORIZONTAL) {
							helper.setBlock(log.above(y).relative(side), Blocks.AIR);
						}
					}
				})
				.thenIdle(25)
				.thenExecute(() -> check(helper,
						AimReader.read(player, rig.plane.getMainNode().getGrid()).kind() == Kind.NOTHING,
						"a bare trunk is still marked"))
				.thenSucceed();
	}

	private static void fillChest(GameTestHelper helper) {
		for (int slot = 0; slot < 27; slot++) {
			BusNetwork.chest(helper).setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
		}
	}

	private static void store(GameTestHelper helper, RuleExportBusPart bus) {
		var storage = BusNetwork.grid(helper, bus).getStorageService().getInventory();
		int types = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			AEItemKey key = AEItemKey.of(new ItemStack(item));
			if (types < TYPES && key != null && item != Items.COBBLESTONE
					&& storage.insert(key, 5, Actionable.MODULATE, IActionSource.empty()) > 0) {
				types++;
			}
		}
		check(helper, types == TYPES, "only stored " + types + " types");
	}

	private static final class Listed implements MEStorage {
		private long amount;

		@Override
		public void getAvailableStacks(KeyCounter out) {
			out.add(IRON_BLOCK, amount);
		}

		@Override
		public Component getDescription() {
			return Component.literal("listed");
		}
	}

	/** Storage that counts how often it is offered iron, and takes it only once it is open. */
	private static final class Knocks implements MEStorage {
		private int tries;
		private long held;
		private boolean open;

		IStorageProvider provider() {
			return mounts -> mounts.mount(this);
		}

		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (!what.equals(IRON)) {
				return 0;
			}
			tries++;
			if (!open) {
				return 0;
			}
			held += mode == Actionable.MODULATE ? amount : 0;
			return amount;
		}

		@Override
		public Component getDescription() {
			return Component.literal("counting storage");
		}
	}

	private HardeningRound30Tests() {
	}
}
