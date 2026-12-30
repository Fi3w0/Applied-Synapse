package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.me.storage.NetworkStorage;

/**
 * Hardening round 34: a Rule bus broken while it delivers what it held back, and storages that
 * report more or less than they moved.
 */
final class HardeningRound34Tests {
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	private HardeningRound34Tests() {
	}

	/**
	 * If a Rule bus is broken mid-insert while delivering held-back items, the items already
	 * accepted by the target must not also be dropped, the unaccepted remainder must drop once,
	 * and heldBack must never wedge negative.
	 */
	static void heldBackBreakMidDeliverConservesItems(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		long[] accepted = { 0 };
		boolean[] broke = { false };
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
							.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					MEStorage breakingTarget = new MEStorage() {
						@Override
						public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
							long take = Math.min(amount, 10);
							if (mode == Actionable.SIMULATE) {
								return take;
							}
							accepted[0] += take;
							if (!broke[0]) {
								broke[0] = true;
								helper.getLevel().destroyBlock(helper.absolutePos(BusNetwork.BUS), true);
							}
							return take;
						}

						@Override
						public Component getDescription() {
							return Component.literal("breaking-target");
						}
					};
					((NetworkStorage) BusNetwork.grid(helper, bus).getStorageService().getInventory())
							.mount(10, breakingTarget);
					bus.holdBack(IRON, 32);
					bus.holdBack(GOLD, 32);
				})
				.thenWaitUntil(() -> check(helper, broke[0], "breakingTarget was never reached"))
				.thenExecute(() -> {
					long dropped = helper.getEntities(EntityType.ITEM, BusNetwork.BUS, 4).stream()
							.filter(e -> e.getItem().is(Items.IRON_INGOT) || e.getItem().is(Items.GOLD_INGOT))
							.mapToLong(e -> e.getItem().getCount())
							.sum();
					check(helper, accepted[0] == 10 && dropped == 54,
							"heldBack break mid-deliver conserved wrong count: accepted=" + accepted[0]
									+ " dropped=" + dropped + " (expected 10 + 54 = 64)");
					check(helper, bus.heldBackAmount() >= 0,
							"heldBack wedged negative: " + bus.heldBackAmount());
				})
				.thenSucceed();
	}

	/** The Rule buses move what they asked for, not what a faulty storage claims it gave, as AE2's own wrappers do. */
	static void busesClampOverReportedExtract(GameTestHelper helper) {
		IEnergySource power = (amount, mode, multiplier) -> amount;
		IActionSource src = IActionSource.empty();

		// 1. RuleImportBusPart.pull: faulty MODULATE extract returning > wanted.
		long[] sinkCount = { 0 };
		MEStorage countingSink = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				if (mode == Actionable.MODULATE) {
					sinkCount[0] += amount;
				}
				return amount;
			}

			@Override
			public Component getDescription() {
				return Component.literal("counting-sink");
			}
		};
		MEStorage overExtractSource = new MEStorage() {
			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
				return mode == Actionable.SIMULATE ? amount : amount + 20;
			}

			@Override
			public Component getDescription() {
				return Component.literal("over-extract-source");
			}
		};
		KeyCounter impHeld = new KeyCounter();
		long imported = RuleImportBusPart.pull(overExtractSource, countingSink, power, IRON, 8, src, impHeld::add);
		check(helper, imported == 8 && sinkCount[0] == 8 && impHeld.isEmpty(),
				"RuleImportBusPart.pull duplicated on over-extract: imported=" + imported + " sink=" + sinkCount[0]);

		// 2. RuleExportBusPart.push: faulty MODULATE extract returning > wanted.
		long[] outCount = { 0 };
		MEStorage cappedOut = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				long take = Math.min(amount, 8);
				if (mode == Actionable.MODULATE) {
					outCount[0] += take;
				}
				return take;
			}

			@Override
			public Component getDescription() {
				return Component.literal("capped-out");
			}
		};
		KeyCounter expHeld = new KeyCounter();
		long exported = RuleExportBusPart.push(overExtractSource, overExtractSource, cappedOut, power, IRON, 8, src,
				expHeld::add);
		check(helper, exported == 8 && outCount[0] == 8 && expHeld.isEmpty(),
				"RuleExportBusPart.push duplicated on over-extract: exported=" + exported
						+ " out=" + outCount[0] + " held=" + expHeld.get(IRON));
		helper.succeed();
	}

	/** A Stock Keeper over its maximum exports what fits, not what a faulty storage claims it gave. */
	static void keeperClampsOverReportedExtract(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		helper.setBlock(KEEPER.above(), Blocks.CHEST);
		ChestBlockEntity chest = ChestBlockEntity.class.cast(helper.getBlockEntity(KEEPER.above()));
		for (int slot = 1; slot < 27; slot++) {
			chest.setItem(slot, new ItemStack(Items.STICK, 64));
		}
		chest.setItem(0, new ItemStack(Items.IRON_INGOT, 56)); // room for exactly 8 iron

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
							.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					MEStorage overExtractNet = new MEStorage() {
						@Override
						public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
							if (!IRON.equals(what)) {
								return 0;
							}
							return mode == Actionable.SIMULATE ? Math.min(amount, 100) : amount + 20;
						}

						@Override
						public Component getDescription() {
							return Component.literal("over-extract-net");
						}
					};
					((NetworkStorage) StockKeeperTests.grid(helper, keeper).getStorageService().getInventory())
							.mount(10, overExtractNet);
					keeper.setRuleItem(0, IRON);
					keeper.setRuleTarget(0, 0);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(10));
					keeper.runRules();
					check(helper, keeper.store().isEmpty(),
							"RuleRunner.remove duplicated over-extracted surplus into keeper.store(): "
									+ keeper.store().entries());
				})
				.thenSucceed();
	}
}
