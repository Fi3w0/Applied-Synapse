package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/**
 * A Rule Import Bus move where the network takes less than it promised and the source is an
 * output slot that refuses items back: the rest is held by the bus, nothing is voided.
 */
final class HeldBackTests {
	private static final AEKey IRON = AEItemKey.of(Items.IRON_INGOT);

	static void importNeverVoids(GameTestHelper helper) {
		IEnergySource power = (amount, mode, multiplier) -> amount;
		IActionSource source = IActionSource.empty();

		Source outputSlot = new Source(false);
		KeyCounter held = new KeyCounter();
		long stored = RuleImportBusPart.pull(outputSlot, new ShortNetwork(), power, IRON, 64, source, held::add);
		check(helper, stored == 10, "network should take 10, took " + stored);
		check(helper, held.get(IRON) == 54, "bus should hold 54, holds " + held.get(IRON));
		check(helper, stored + held.get(IRON) + outputSlot.count == 64, "items were voided");

		Source chest = new Source(true);
		KeyCounter none = new KeyCounter();
		RuleImportBusPart.pull(chest, new ShortNetwork(), power, IRON, 64, source, none::add);
		check(helper, chest.count == 54, "a chest should get 54 back, has " + chest.count);
		check(helper, none.isEmpty(), "nothing should be held when the source takes it back");

		// Export bus: target promises 64 on simulate, takes only 10; network refuses return -> 54 held back.
		Source fullNetwork = new Source(false);
		KeyCounter exportHeld = new KeyCounter();
		long sent = RuleExportBusPart.push(fullNetwork, fullNetwork, new ShortNetwork(), power, IRON, 64, source,
				exportHeld::add);
		check(helper, sent == 10, "export target should take 10, took " + sent);
		check(helper, exportHeld.get(IRON) == 54, "export bus should hold 54, holds " + exportHeld.get(IRON));
		check(helper, sent + exportHeld.get(IRON) + fullNetwork.count == 64, "export voided items");

		// Export bus with accepting network: 54 returns cleanly and nothing is held back.
		Source roomyNetwork = new Source(true);
		KeyCounter exportNone = new KeyCounter();
		long sent2 = RuleExportBusPart.push(roomyNetwork, roomyNetwork, new ShortNetwork(), power, IRON, 64, source,
				exportNone::add);
		check(helper, sent2 == 10 && roomyNetwork.count == 54 && exportNone.isEmpty(),
				"export did not return remainder cleanly");
		helper.succeed();
	}

	/** 64 iron; takes items back only when {@code acceptsBack}. */
	private static final class Source implements MEStorage {
		private final boolean acceptsBack;
		long count = 64;

		Source(boolean acceptsBack) {
			this.acceptsBack = acceptsBack;
		}

		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			long taken = Math.min(amount, count);
			if (mode == Actionable.MODULATE) {
				count -= taken;
			}
			return taken;
		}

		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (!acceptsBack) {
				return 0;
			}
			if (mode == Actionable.MODULATE) {
				count += amount;
			}
			return amount;
		}

		@Override
		public Component getDescription() {
			return Component.literal("source");
		}
	}

	/** Promises everything on simulate, then takes only 10. */
	private static final class ShortNetwork implements MEStorage {
		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			return mode == Actionable.SIMULATE ? amount : Math.min(amount, 10);
		}

		@Override
		public Component getDescription() {
			return Component.literal("network");
		}
	}

	private HeldBackTests() {
	}
}
