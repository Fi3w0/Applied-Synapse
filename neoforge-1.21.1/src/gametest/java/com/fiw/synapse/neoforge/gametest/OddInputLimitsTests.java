package com.fiw.synapse.neoforge.gametest;

import net.neoforged.neoforge.items.ItemStackHandler;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;


import appeng.api.stacks.AEItemKey;

/** Hardening round 21: storage that adds up past the largest int, and a cooldown far in the future. */
final class OddInputLimitsTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/**
	 * A cooldown saved far ahead of the world's time (the config was lowered since, or the world's
	 * time went back) is cut to a full one, instead of starting over at every look.
	 */
	static void totemCooldownFarAhead(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.TOTEM_OF_UNDYING, 1);
			Player player = rig.wearer(rig.ring(RingRig.card(RingCard.TOTEM_BACKUP)));
			for (long ready : new long[] {helper.getLevel().getGameTime() + 100_000_000L, Long.MAX_VALUE}) {
				RingContent.totemReady.set(player, ready);
				RingService.totemUsed(player, InteractionHand.OFF_HAND);
				RingService.tick(player);
				check(helper, player.getOffhandItem().isEmpty(), "a totem within the cooldown");
				long left = RingContent.totemReady.get(player) - helper.getLevel().getGameTime();
				check(helper, left > 0 && left <= RingContent.settings.get().totemCooldown(),
						"the card still waits " + left + " ticks");
			}
			RingService.forget(player);
		}).thenSucceed();
	}

	/** With a Regulator Card, bottomless storage already holds more than N: nothing is sent. */
	static void exportToBottomless(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		ItemStackHandler target = bottomless(helper, 1);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, IRON, 64);
					bus.getUpgrades().addItems(ironFilter());
					bus.getUpgrades().addItems(RegulatorTests.regulator(16));
				})
				.thenIdle(60)
				.thenExecute(() -> check(helper, held(target) == 2 && BusNetwork.stored(helper, bus, IRON) == 64,
						"sent iron past N: " + held(target)))
				.thenSucceed();
	}

	/** Bottomless storage is not empty: the import bus takes from it. */
	static void importFromBottomless(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		ItemStackHandler target = bottomless(helper, 10);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(ironFilter());
					bus.getUpgrades().addItems(RegulatorTests.regulator(16));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, IRON) == 20 && held(target) == 0,
						"iron left behind: " + held(target)))
				.thenSucceed();
	}

	/** A Rule Storage Bus shows bottomless storage as the largest amount, and its Regulator Card holds. */
	static void storageBusOnBottomless(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		ItemStackHandler target = bottomless(helper, 1);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(ironFilter());
					bus.getUpgrades().addItems(RegulatorTests.regulator(16));
					bus.setPriority(1);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, IRON) == 2L * Integer.MAX_VALUE,
						"the network sees " + BusNetwork.stored(helper, bus, IRON)))
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, IRON, 20);
					check(helper, held(target) == 2, "stored iron past N: " + held(target));
				})
				.thenSucceed();
	}

	private static ItemStackHandler bottomless(GameTestHelper helper, int each) {
		helper.setBlock(BusNetwork.CHEST, Blocks.LODESTONE);
		return SwitchableInventory.offerBottomless(helper, BusNetwork.CHEST, each);
	}

	private static ItemStack ironFilter() {
		return BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true));
	}

	/** What the two slots really hold. */
	private static int held(ItemStackHandler inventory) {
		return java.util.stream.IntStream.range(0, inventory.getSlots())
				.map(i -> inventory.extractItem(i, 64, true).getCount()).sum();
	}

	private OddInputLimitsTests() {
	}
}
