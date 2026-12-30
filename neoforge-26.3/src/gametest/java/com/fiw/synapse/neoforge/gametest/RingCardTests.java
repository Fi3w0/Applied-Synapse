package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.RingRig.card;
import static com.fiw.synapse.neoforge.gametest.RingRig.energy;
import static com.fiw.synapse.neoforge.gametest.RingRig.worn;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.QuickDeposit;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingOptions;
import com.fiw.synapse.ring.RingService;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import it.unimi.dsi.fastutil.ints.IntList;

/** Game tests of the ring's function cards against a real network. */
final class RingCardTests {
	/** Ticks for the network to list items inserted this tick. */
	private static final int STORAGE_TICKS = 3;

	private RingCardTests() {
	}

	/** Auto-feed eats bread and leaves denied food alone; with only denied food it eats nothing. */
	static void autoFeed(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		Player[] starving = new Player[1];
		// The network's item list refreshes on its next tick, so each insert gets a short wait.
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> rig.insert(Items.ROTTEN_FLESH, 10))
				.thenIdle(STORAGE_TICKS).thenExecute(() -> {
					starving[0] = rig.wearer(rig.ring(card(RingCard.AUTO_FEED)));
					starving[0].getFoodData().setFoodLevel(6);
					RingService.update(starving[0]);
					check(helper, starving[0].getFoodData().getFoodLevel() == 6, "ate denied food");
					check(helper, rig.stored(Items.ROTTEN_FLESH) == 10, "rotten flesh was taken");
					rig.insert(Items.BREAD, 3);
				}).thenIdle(STORAGE_TICKS).thenExecute(() -> {
					RingService.update(starving[0]);
					int food = starving[0].getFoodData().getFoodLevel();
					check(helper, food == 11, "food " + food);
					check(helper, rig.stored(Items.BREAD) == 2, "bread " + rig.stored(Items.BREAD));
				}).thenSucceed();
	}

	/** A bow with no arrows draws one from the network; tipped arrows stay unless allowed. */
	static void arrowSupply(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		AEItemKey tipped = AEItemKey.of(PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.SWIFTNESS));
		Player[] archer = new Player[1];
		ItemStack bow = new ItemStack(Items.BOW);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> rig.insert(tipped, 5))
				.thenIdle(STORAGE_TICKS).thenExecute(() -> {
					archer[0] = rig.wearer(rig.ring(card(RingCard.ARROW_SUPPLY)));
					archer[0].setItemInHand(InteractionHand.MAIN_HAND, bow);
					check(helper, archer[0].getProjectile(bow).isEmpty(), "took a tipped arrow without leave");

					ItemStack ring = worn(archer[0]);
					MeRingItem.setOptions(ring, MeRingItem.options(ring).withTippedArrows(true));
					check(helper, archer[0].getProjectile(bow).is(Items.TIPPED_ARROW), "no tipped arrow when allowed");
					check(helper, rig.stored(tipped) == 4, "tipped arrows left " + rig.stored(tipped));
					rig.insert(Items.ARROW, 2);
				}).thenIdle(STORAGE_TICKS).thenExecute(() -> {
					archer[0].getInventory().clearContent();
					archer[0].setItemInHand(InteractionHand.MAIN_HAND, bow);
					ItemStack arrow = archer[0].getProjectile(bow);
					check(helper, arrow.is(Items.ARROW) && arrow.getCount() == 1, "not one plain arrow: " + arrow);
					check(helper, rig.stored(Items.ARROW) == 1, "arrows left " + rig.stored(Items.ARROW));
				}).thenSucceed();
	}

	/** After a totem, a new one goes in the offhand; within the cooldown nothing happens. */
	static void totemBackup(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.TOTEM_OF_UNDYING, 2);
			Player player = rig.wearer(rig.ring(card(RingCard.TOTEM_BACKUP)));
			RingService.totemUsed(player, InteractionHand.OFF_HAND);
			RingService.tick(player);
			check(helper, player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "no totem in the offhand");
			check(helper, rig.stored(Items.TOTEM_OF_UNDYING) == 1, "totems " + rig.stored(Items.TOTEM_OF_UNDYING));

			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			RingService.totemUsed(player, InteractionHand.OFF_HAND);
			RingService.tick(player);
			check(helper, player.getOffhandItem().isEmpty(), "a second totem within the cooldown");
			check(helper, rig.stored(Items.TOTEM_OF_UNDYING) == 1, "the second totem was taken");
		}).thenSucceed();
	}

	/** Gliding, the offhand fills with plain rockets, never ones with stars; standing, nothing moves. */
	static void rocketSupply(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			ItemStack starred = new ItemStack(Items.FIREWORK_ROCKET);
			starred.set(DataComponents.FIREWORKS, new Fireworks(3, List.of(new FireworkExplosion(
					FireworkExplosion.Shape.BURST, IntList.of(0xFF0000), IntList.of(), false, false))));
			ItemStack plain = new ItemStack(Items.FIREWORK_ROCKET);
			plain.set(DataComponents.FIREWORKS, new Fireworks(2, List.of()));
			rig.insert(AEItemKey.of(starred), 64);
			rig.insert(AEItemKey.of(plain), 64);
			Player player = rig.wearer(rig.ring(card(RingCard.ROCKET_SUPPLY)));
			RingService.update(player);
			check(helper, player.getOffhandItem().isEmpty(), "rockets while standing");

			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
			player.startFallFlying();
			check(helper, player.isFallFlying(), "the test player does not glide");
			RingService.update(player);
			ItemStack offhand = player.getOffhandItem();
			int kept = RingContent.settings.get().rocketsKept();
			check(helper, AEItemKey.of(plain).matches(offhand) && offhand.getCount() == kept, "offhand " + offhand);
			check(helper, rig.stored(AEItemKey.of(starred)) == 64, "a rocket with stars was taken");
		}).thenSucceed();
	}

	/** Quick deposit sends the main inventory, keeps the hotbar; with the card off nothing moves. */
	static void quickDeposit(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring(card(RingCard.QUICK_DEPOSIT));
			MeRingItem.setOptions(ring, RingOptions.DEFAULT.toggle(RingCard.QUICK_DEPOSIT));
			Player player = rig.wearer(ring);
			player.getInventory().setItem(0, new ItemStack(Items.STONE, 10));
			player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 30));
			RingActionPayload.of(RingActionPayload.Action.QUICK_DEPOSIT).apply(player);
			check(helper, rig.stored(Items.COBBLESTONE) == 0, "deposited with the card off");

			new RingActionPayload(RingActionPayload.Action.TOGGLE_CARD, RingCard.QUICK_DEPOSIT.ordinal(), "").apply(player);
			RingActionPayload.of(RingActionPayload.Action.QUICK_DEPOSIT).apply(player);
			check(helper, rig.stored(Items.COBBLESTONE) == 30, "cobblestone " + rig.stored(Items.COBBLESTONE));
			check(helper, player.getInventory().getItem(20).isEmpty(), "the main slot is not empty");
			check(helper, player.getInventory().getItem(0).getCount() == 10, "the hotbar was deposited");
			check(helper, rig.stored(Items.STONE) == 0, "stone from the hotbar went in");
		}).thenSucceed();
	}

	/** Every press of the deposit key gets an answer that says what to do about it. */
	static void quickDepositAnswers(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			Player player = rig.wearer(ItemStack.EMPTY);
			answers(helper, player, "not_worn");
			RingContent.slot.set(player, new ItemStack(RingContent.ring.get()));
			answers(helper, player, "offline");
			RingContent.slot.set(player, rig.ring());
			answers(helper, player, "deposit.no_card");
			ItemStack ring = rig.ring(card(RingCard.QUICK_DEPOSIT));
			MeRingItem.setOptions(ring, RingOptions.DEFAULT.toggle(RingCard.QUICK_DEPOSIT));
			RingContent.slot.set(player, ring);
			answers(helper, player, "deposit.off");
			MeRingItem.setOptions(ring, RingOptions.DEFAULT);
			RingContent.slot.set(player, ring);
			player.getInventory().setItem(0, new ItemStack(Items.STONE, 10));
			answers(helper, player, "deposit.empty");
			player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 30));
			answers(helper, player, "deposited");
			check(helper, rig.stored(Items.COBBLESTONE) == 30, "cobblestone " + rig.stored(Items.COBBLESTONE));
			// Energy for ten items only: the player hears that some are left.
			MeRingItem item = (MeRingItem) ring.getItem();
			ItemStack weak = rig.ring(card(RingCard.QUICK_DEPOSIT));
			item.extractAEPower(weak, Double.MAX_VALUE, Actionable.MODULATE);
			item.injectAEPower(weak, 10 * RingContent.settings.get().energyPerItem(), Actionable.MODULATE);
			RingContent.slot.set(player, weak);
			player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 30));
			answers(helper, player, "deposit.partly");
			check(helper, player.getInventory().getItem(20).getCount() == 20,
					"left " + player.getInventory().getItem(20).getCount());
			RingContent.slot.set(player, ring);
			helper.setBlock(RingRig.DRIVE, Blocks.AIR);
			player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 30));
			answers(helper, player, "deposit.no_room");
			check(helper, player.getInventory().getItem(20).getCount() == 30, "cobblestone lost");
		}).thenSucceed();
	}

	private static void answers(GameTestHelper helper, Player player, String expected) {
		String key = QuickDeposit.press(player).getContents() instanceof TranslatableContents text ? text.getKey() : "";
		check(helper, key.equals("ring.applied_synapse." + expected), "expected " + expected + ", got " + key);
	}

	/** In range the Recharge card fills the ring from the network; out of range it does not. */
	static void recharge(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring(card(RingCard.RECHARGE));
			MeRingItem item = (MeRingItem) ring.getItem();
			item.extractAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
			Player far = rig.wearer(ring.copy());
			far.setPos(far.getX() + 40, far.getY(), far.getZ());
			RingService.update(far);
			check(helper, energy(worn(far)) == 0, "recharged out of range");

			Player near = rig.wearer(ring);
			RingService.update(near);
			check(helper, energy(worn(near)) > 0, "not recharged in range");
		}).thenSucceed();
	}
}
