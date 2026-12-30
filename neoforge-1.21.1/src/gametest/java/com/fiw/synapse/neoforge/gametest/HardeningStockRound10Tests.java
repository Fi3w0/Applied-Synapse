package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.me.storage.NetworkStorage;

/** Hardening round 10: Stock Keeper mid-begin power drop and faulty cap-export refund clamping. */
final class HardeningStockRound10Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey IRON_BLOCK = AEItemKey.of(Items.IRON_BLOCK);

	/**
	 * (1) If grid power drops between BuiltInCrafter.begin's ingredient extract and startPaid,
	 * the extracted ingredients must be refunded to outbox instead of voided.
	 * (2) If a faulty mounted storage returns a negative count when RuleRunner.remove refunds
	 * unexported cap excess back to the network, Stock Keeper must not duplicate items into store.
	 */
	static void stockKeeperPowerDropAndFaultyRefund(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		// Swap creative energy cell for a finite energy cell, charged before boot so the grid is active.
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.ENERGY_CELL.block());
		EnergyCellBlockEntity cell = EnergyCellBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(0, 1, 1)));
		cell.injectAEPower(1000, Actionable.MODULATE);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, keeper.node().isActive(), "keeper not active");
					// Remove the drive cell and mount a custom storage that holds 100 iron and drains
					// the finite energy cell the moment MODULATE extract runs.
					DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
							.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					long[] held = { 100 };
					MEStorage drainingStorage = new MEStorage() {
						@Override
						public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
							if (!IRON.equals(what)) {
								return 0;
							}
							long take = Math.min(amount, held[0]);
							if (mode == Actionable.MODULATE && take > 0) {
								held[0] -= take;
								var energy = keeper.node().getGrid().getEnergyService();
								energy.extractAEPower(Double.MAX_VALUE, Actionable.MODULATE, PowerMultiplier.ONE);
							}
							return take;
						}

						@Override
						public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
							if (!IRON.equals(what)) {
								return 0;
							}
							if (mode == Actionable.MODULATE) {
								held[0] += amount;
							}
							return amount;
						}

						@Override
						public void getAvailableStacks(KeyCounter out) {
							if (held[0] > 0) {
								out.add(IRON, held[0]);
							}
						}

						@Override
						public Component getDescription() {
							return Component.literal("draining-storage");
						}
					};
					NetworkStorage net = (NetworkStorage) keeper.node().getGrid().getStorageService().getInventory();
					net.mount(10, drainingStorage);
					keeper.setRuleItem(0, IRON);
					keeper.setRuleTarget(0, 10);
					keeper.runRules();
					// Recharge so outbox flushes back to storage on the next tick.
					cell.injectAEPower(1000, Actionable.MODULATE);
					long total = held[0] + keeper.store().count(IRON) + 9 * keeper.store().count(IRON_BLOCK)
							+ (keeper.crafterBusy() ? 9 : 0);
					// Also account for any iron buffered in outbox by letting one tick flush it.
					if (total < 100) {
						keeper.tickingRequest(keeper.node().getNode(), 1);
						total = held[0] + keeper.store().count(IRON) + 9 * keeper.store().count(IRON_BLOCK)
								+ (keeper.crafterBusy() ? 9 : 0);
					}
					check(helper, total == 100,
							"power drop mid-begin voided iron: held=" + held[0] + " store=" + keeper.store().count(IRON)
									+ " total=" + total);

					// Part 2: Faulty storage returning -10 on refund insert during RuleRunner.remove.
					net.unmount(drainingStorage);
					helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
					helper.setBlock(StockKeeperTests.KEEPER.above(), Blocks.FURNACE);
					long[] capHeld = { 200 };
					MEStorage negRefundStorage = new MEStorage() {
						@Override
						public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
							if (!IRON.equals(what)) {
								return 0;
							}
							long take = Math.min(amount, capHeld[0]);
							if (mode == Actionable.MODULATE) {
								capHeld[0] -= take;
							}
							return take;
						}

						@Override
						public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
							return -10;
						}

						@Override
						public void getAvailableStacks(KeyCounter out) {
							if (capHeld[0] > 0) {
								out.add(IRON, capHeld[0]);
							}
						}

						@Override
						public Component getDescription() {
							return Component.literal("neg-refund");
						}
					};
					net.mount(10, negRefundStorage);
					keeper.setRuleTarget(0, 10);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(50));
					keeper.runRules();
					long afterCap = capHeld[0] + keeper.store().count(IRON) + 9 * keeper.store().count(IRON_BLOCK)
							+ (keeper.crafterBusy() ? 9 : 0);
					check(helper, afterCap == 200,
							"negative refund insert duplicated iron: capHeld=" + capHeld[0]
									+ " store=" + keeper.store().count(IRON) + " total=" + afterCap);
				})
				.thenSucceed();
	}

	private HardeningStockRound10Tests() {
	}
}
