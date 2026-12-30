package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.stock.ItemStore;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.me.storage.NetworkStorage;

/** Faulty-handler clamping tests for Rule buses, HeldBack and Stock Keeper ItemStore. */
final class HardeningClampTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/**
	 * Faulty handlers returning negative or over-reported counts must never duplicate items into
	 * heldBack, wedge heldBack negative, or return negative counts from ItemStore.
	 */
	static void faultyHandlersNeverDuplicateOrWedge(GameTestHelper helper) {
		IEnergySource power = (amount, mode, multiplier) -> amount;
		IActionSource src = IActionSource.empty();

		ItemStore store = new ItemStore(() -> {
		});
		store.add(IRON, 10);
		long negRemove = store.extract(IRON, -5, Actionable.MODULATE, src);
		check(helper, negRemove == 0 && store.count(IRON) == 10,
				"ItemStore negative extract returned " + negRemove + ", count=" + store.count(IRON));

		MEStorage negativeReturnSource = new MEStorage() {
			long count = 64;

			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
				long take = Math.min(amount, count);
				if (mode == Actionable.MODULATE) {
					count -= take;
				}
				return take;
			}

			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				return -10;
			}

			@Override
			public Component getDescription() {
				return Component.literal("neg-return-source");
			}
		};
		MEStorage shortNet = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				return mode == Actionable.SIMULATE ? amount : Math.min(amount, 10);
			}

			@Override
			public Component getDescription() {
				return Component.literal("short-net");
			}
		};
		KeyCounter impHeld = new KeyCounter();
		long impStored = RuleImportBusPart.pull(negativeReturnSource, shortNet, power, IRON, 64, src, impHeld::add);
		check(helper, impStored == 10 && impHeld.get(IRON) == 54,
				"negative from.insert duplicated items: stored=" + impStored + " held=" + impHeld.get(IRON));

		MEStorage extractOnlyNet = new MEStorage() {
			long count = 64;

			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource s) {
				long take = Math.min(amount, count);
				if (mode == Actionable.MODULATE) {
					count -= take;
				}
				return take;
			}

			@Override
			public Component getDescription() {
				return Component.literal("extract-only-net");
			}
		};
		MEStorage negTarget = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				return mode == Actionable.SIMULATE ? amount : -10;
			}

			@Override
			public Component getDescription() {
				return Component.literal("neg-target");
			}
		};
		KeyCounter expHeld = new KeyCounter();
		long expSent = RuleExportBusPart.push(extractOnlyNet, extractOnlyNet, negTarget, power, IRON, 64, src,
				expHeld::add);
		check(helper, expSent == 0 && expHeld.get(IRON) == 64,
				"negative out.insert duplicated items: sent=" + expSent + " held=" + expHeld.get(IRON));

		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		MEStorage overReporting = new MEStorage() {
			@Override
			public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
				return amount + 5;
			}

			@Override
			public Component getDescription() {
				return Component.literal("over-reporting");
			}
		};
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
							.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					((NetworkStorage) BusNetwork.grid(helper, bus).getStorageService().getInventory())
							.mount(10, overReporting);
					bus.holdBack(IRON, 12);
				})
				.thenWaitUntil(() -> check(helper, !bus.isHoldingBack(),
						"heldBack wedged after over-reporting insert: amount=" + bus.heldBackAmount()))
				.thenSucceed();
	}

	private HardeningClampTests() {
	}
}
