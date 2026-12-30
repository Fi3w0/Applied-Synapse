package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.filter.Rule;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;

/** What the Rule buses pay with little power left. */
final class BusPriceTests {
	private static final AEItemKey STICK = AEItemKey.of(Items.STICK);

	/** A bus moves only what the network can pay for with AE2's price and the bus's own together. */
	static void busPaysBothPrices(GameTestHelper helper) {
		double extra = BusContent.settings.get().energyPerItem();
		check(helper, extra > 0, "no extra price to test");
		double[] left = { 8 };
		IEnergySource energy = (amount, mode, multiplier) -> {
			double taken = Math.min(amount, left[0]);
			if (mode == Actionable.MODULATE) {
				left[0] -= taken;
			}
			return taken;
		};
		long moved = RuleImportBusPart.pull(new Endless(), new Endless(), energy, STICK, 8, IActionSource.empty(),
				(key, amount) -> check(helper, false, amount + " held back"));
		check(helper, moved > 0 && moved * (1 + extra) <= 8 + 1e-6, "moved " + moved + " for 8 AE");
		// 125 mB of a fluid cost AE2's 1 AE, and a started bucket the extra once.
		AEFluidKey water = AEFluidKey.of(Fluids.WATER);
		int perAe = AEFluidKey.AMOUNT_BUCKET / 8;
		left[0] = 2 + extra;
		moved = RuleImportBusPart.pull(new Endless(), new Endless(), energy, water, 4L * perAe, IActionSource.empty(),
				(key, amount) -> check(helper, false, amount + " held back"));
		check(helper, moved == 2L * perAe, "moved " + moved + " for the price of a quarter bucket");
		left[0] = 9;
		moved = RuleImportBusPart.pull(new Endless(), new Endless(), energy, water, 12L * perAe, IActionSource.empty(),
				(key, amount) -> check(helper, false, amount + " held back"));
		check(helper, moved > 8L * perAe && moved < 9L * perAe && left[0] >= extra - 0.01,
				"moved " + moved + " and left " + left[0] + " AE for the extra");
		helper.succeed();
	}

	/** Gives and takes whatever it is asked for. */
	private static final class Endless implements MEStorage {
		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			return amount;
		}

		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			return amount;
		}

		@Override
		public Component getDescription() {
			return Component.literal("endless");
		}
	}

	private BusPriceTests() {
	}
}
