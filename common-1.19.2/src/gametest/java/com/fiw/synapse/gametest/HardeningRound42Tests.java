package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleIOBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.items.tools.NetworkToolItem;
import appeng.me.storage.NetworkStorage;
import appeng.menu.SlotSemantics;

/**
 * Hardening round 42: storage that leaves the network in the middle of a move, and items that go
 * into the network while a screen still shows what is inside them.
 */
final class HardeningRound42Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final BlockPos BASE_DRIVE = new BlockPos(1, 1, 1);
	private static final BlockPos BROKEN_DRIVE = new BlockPos(2, 1, 0);

	private HardeningRound42Tests() {
	}

	/** Moves iron once, up to a limit, and breaks a block while it does. */
	private static final class Breaker implements MEStorage {
		private final Runnable breaks;
		private final long limit;
		private boolean broke;
		long iron;

		Breaker(long iron, long limit, Runnable breaks) {
			this.iron = iron;
			this.limit = limit;
			this.breaks = breaks;
		}

		private long move(AEKey what, long amount, Actionable mode, int sign) {
			if (broke || !IRON.equals(what)) {
				return 0;
			}
			long moved = Math.min(amount, limit);
			if (mode == Actionable.MODULATE) {
				broke = true;
				iron += sign * moved;
				breaks.run();
			}
			return moved;
		}

		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			return iron > 0 ? 0 : move(what, amount, mode, 1);
		}

		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			return iron > 0 ? move(what, amount, mode, -1) : 0;
		}

		@Override
		public void getAvailableStacks(KeyCounter out) {
			out.add(IRON, iron);
		}

		@Override
		public Component getDescription() {
			return Component.literal("round-42-breaker");
		}
	}

	private static void breakBlock(GameTestHelper helper, BlockPos pos) {
		helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
	}

	private static void ironOnly(RuleIOBusPart bus, int bound) {
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "iron_ingot", true)));
		bus.setPriority(bound);
		bus.setBoundEnabled(true);
	}

	private static DriveBlockEntity secondDrive(GameTestHelper helper, int priority, int iron) {
		helper.setBlock(BROKEN_DRIVE, AEBlocks.DRIVE.block());
		DriveBlockEntity drive = DriveBlockEntity.class.cast(TestCompat.at(helper, BROKEN_DRIVE));
		drive.setPriority(priority);
		ItemStack cell = AEItems.ITEM_CELL_1K.stack();
		if (iron > 0) {
			StorageCells.getCellInventory(cell, null).insert(IRON, iron, Actionable.MODULATE, IActionSource.empty());
		}
		drive.getInternalInventory().setItemDirect(0, cell);
		return drive;
	}

	private static long ironIn(ItemStack stack) {
		if (stack.is(Items.IRON_INGOT)) {
			return stack.getCount();
		}
		var cell = StorageCells.getCellInventory(stack, null);
		return cell == null ? 0 : cell.getAvailableStacks().get(IRON);
	}

	/** Iron on the ground, loose or in the cell that fell out of the broken drive. */
	private static long ironOnGround(GameTestHelper helper) {
		return helper.getEntities(EntityType.ITEM, BROKEN_DRIVE, 4).stream()
				.mapToLong(entity -> ironIn(entity.getItem())).sum();
	}

	private static void mount(GameTestHelper helper, RuleIOBusPart bus, int priority, Breaker breaker) {
		var storage = BusNetwork.grid(helper, bus).getStorageService();
		((NetworkStorage) storage.getInventory()).mount(priority, breaker);
		storage.invalidateCache();
	}

	/** With a priority bound, what a drive broken in mid-move did not take goes to the next one, not into its fallen cell. */
	static void boundedImportSkipsBrokenDrive(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		secondDrive(helper, 10, 0);
		Breaker breaker = new Breaker(0, 4, () -> breakBlock(helper, BROKEN_DRIVE));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					mount(helper, bus, 20, breaker);
					ironOnly(bus, 0);
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 40));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0
						&& !bus.isHoldingBack(), "still importing"))
				.thenExecute(() -> {
					check(helper, helper.getBlockState(BROKEN_DRIVE).isAir(), "the drive was not broken");
					long stored = BusNetwork.stored(helper, bus, IRON);
					long ground = ironOnGround(helper);
					check(helper, stored + ground == 40, "of 40 iron, " + stored + " on the network and " + ground
							+ " on the ground");
				})
				.thenSucceed();
	}

	/** With a priority bound, nothing more comes out of the cell of a drive that broke and dropped it in mid-move. */
	static void boundedExportSkipsBrokenDrive(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		secondDrive(helper, -10, 20);
		Breaker breaker = new Breaker(4, 4, () -> breakBlock(helper, BROKEN_DRIVE));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					mount(helper, bus, -20, breaker);
					ironOnly(bus, 0);
				})
				.thenWaitUntil(() -> check(helper, helper.getBlockState(BROKEN_DRIVE).isAir(), "nothing exported"))
				.thenIdle(10)
				.thenExecute(() -> {
					long chest = BusNetwork.inChest(helper, Items.IRON_INGOT);
					long ground = ironOnGround(helper);
					check(helper, chest == 4 && ground == 20, "of 24 iron, " + chest + " in the chest and " + ground
							+ " on the ground");
				})
				.thenSucceed();
	}

	/** A Stock Keeper broken by its first rule must not delete anything for the next, nor give what dropped with it. */
	static void brokenKeeperStopsItsRules(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		// The keeper ends the line, so the rest stays one network when it goes.
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
		helper.setBlock(KEEPER.above(), Blocks.CHEST);
		Breaker breaker = new Breaker(100, 100, () -> breakBlock(helper, KEEPER));
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					var network = StockKeeperTests.grid(helper, keeper).getStorageService().getInventory();
					network.insert(GOLD, 100, Actionable.MODULATE, IActionSource.empty());
					((NetworkStorage) network).mount(10, breaker);
					keeper.store().add(COBBLE, 5);
					keeper.setRuleItem(0, IRON);
					keeper.setRuleTarget(0, 0);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(1));
					keeper.setRuleItem(1, GOLD);
					keeper.setRuleTarget(1, 0);
					keeper.setRuleOptions(1, RuleOptions.NONE.withMax(20).withVoidExtra(true));
					keeper.runRules();
					check(helper, keeper.isRemoved(), "the keeper was not broken");
					long gold = inBaseDrive(helper, GOLD);
					check(helper, gold == 100, "a removed keeper deleted gold: " + gold + " of 100 left");
					long again = keeper.store().extract(COBBLE, 5, Actionable.MODULATE, IActionSource.empty());
					check(helper, again == 0, "a removed keeper gave " + again + " items that dropped with it");
				})
				.thenSucceed();
	}

	private static long inBaseDrive(GameTestHelper helper, AEItemKey key) {
		var cell = StorageCells.getCellInventory(DriveBlockEntity.class.cast(TestCompat.at(helper, BASE_DRIVE))
				.getInternalInventory().getStackInSlot(0), null);
		return cell.getAvailableStacks().get(key);
	}

	/** Quick deposit takes a Network Tool whose cards an open screen offers: the screen must not give them out as well. */
	static void depositClosesScreensOfDepositedItems(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos keeperPos = new BlockPos(3, 1, 1);
		helper.setBlock(keeperPos, StockContent.block.get());
		var player = SecurityNetwork.player(helper, "depositor");
		helper.startSequence().thenIdle(StockKeeperTests.BOOT_TICKS).thenExecute(() -> {
			player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
			RingContent.slot.set(player, rig.ring(RingRig.card(RingCard.QUICK_DEPOSIT)));
			ItemStack tool = AEItems.NETWORK_TOOL.stack();
			((NetworkToolItem) tool.getItem()).getMenuHost(player, 0, tool, null).getInventory().addItems(AEItems.SPEED_CARD.stack(3));
			AEItemKey toolKey = AEItemKey.of(tool);
			player.getInventory().setItem(20, tool);
			var keeper = StockKeeperBlockEntity.class.cast(TestCompat.at(helper, keeperPos));
			var menu = (StockKeeperMenu) keeper.createMenu(1, player.getInventory(), player);
			player.containerMenu = menu;
			RingActionPayload.of(RingActionPayload.Action.QUICK_DEPOSIT).apply(player);
			check(helper, rig.stored(toolKey) == 1, "the tool and its three cards were not deposited");
			// A click that arrives in the same tick, before the menu notices that the tool is gone.
			if (player.containerMenu == menu) {
				menu.clicked(menu.getSlots(SlotSemantics.TOOLBOX).get(0).index, 0, ClickType.PICKUP, player);
			}
			int taken = menu.getCarried().getCount() + player.getInventory().countItem(AEItems.SPEED_CARD.asItem());
			check(helper, taken == 0, taken + " cards came out of the deposited tool");
		}).thenSucceed();
	}
}
