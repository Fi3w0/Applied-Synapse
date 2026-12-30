package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.RingRig.card;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The Totem backup card after deadly damage, as in play: Minecraft uses the totem and the card replaces it. */
final class TotemBackupTests {
	private TotemBackupTests() {
	}

	/** Deadly damage uses the offhand's totem, and the next one is there a tick later. */
	static void deadlyDamage(GameTestHelper helper) {
		with(helper, 2, (rig, player) -> {
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			kill(helper, player);
			check(helper, player.getOffhandItem().isEmpty(), "the used totem is still there");
			RingService.tick(player);
			check(helper, player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "no new totem in the offhand");
			check(helper, rig.stored(Items.TOTEM_OF_UNDYING) == 1, "not one totem taken");
		});
	}

	/** With a shield in the offhand the new totem goes back into the slot of the used one. The shield stays. */
	static void besideShield(GameTestHelper helper) {
		with(helper, 1, (rig, player) -> {
			player.getInventory().setSelectedSlot(3);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
			kill(helper, player);
			player.getInventory().setSelectedSlot(5);
			RingService.tick(player);
			check(helper, player.getInventory().getItem(3).is(Items.TOTEM_OF_UNDYING), "no totem in its old slot");
			check(helper, player.getOffhandItem().is(Items.SHIELD), "the shield is gone");
			check(helper, player.getInventory().getItem(5).isEmpty(), "a totem in the slot held now");
		});
	}

	/** A totem used within the cooldown is replaced when the cooldown ends, once. */
	static void afterCooldown(GameTestHelper helper) {
		with(helper, 3, (rig, player) -> {
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			kill(helper, player);
			RingService.tick(player);
			player.damageCooldownTime = 0;
			kill(helper, player);
			second(player);
			check(helper, player.getOffhandItem().isEmpty(), "a second totem within the cooldown");
			RingContent.totemReady.set(player, 0L);
			second(player);
			check(helper, player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "no totem after the cooldown");
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			RingContent.totemReady.set(player, 0L);
			second(player);
			check(helper, player.getOffhandItem().isEmpty(), "a totem although none was used");
			check(helper, rig.stored(Items.TOTEM_OF_UNDYING) == 1, "totems left " + rig.stored(Items.TOTEM_OF_UNDYING));
		});
	}

	/** With none in the network the card waits; a totem the player puts there ends the wait, death does too. */
	static void waitsAndStops(GameTestHelper helper) {
		with(helper, 0, (rig, player) -> {
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			kill(helper, player);
			RingService.tick(player);
			rig.insert(Items.TOTEM_OF_UNDYING, 3);
			second(player);
			check(helper, player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "no totem once one was stored");

			RingContent.totemReady.set(player, player.level().getGameTime() + 100);
			player.damageCooldownTime = 0;
			kill(helper, player);
			second(player);
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			second(player);
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			RingContent.totemReady.set(player, 0L);
			second(player);
			check(helper, player.getOffhandItem().isEmpty(), "replaced although the player had put one there");

			RingContent.totemReady.set(player, player.level().getGameTime() + 100);
			RingService.totemUsed(player, InteractionHand.OFF_HAND);
			player.setHealth(0);
			second(player);
			player.setHealth(20);
			RingContent.totemReady.set(player, 0L);
			second(player);
			check(helper, player.getOffhandItem().isEmpty(), "a totem from before the death");
			check(helper, rig.stored(Items.TOTEM_OF_UNDYING) == 2, "totems left " + rig.stored(Items.TOTEM_OF_UNDYING));
		});
	}

	private interface Play {
		void run(RingRig rig, Player player);
	}

	private static void with(GameTestHelper helper, int stored, Play play) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			if (stored > 0) {
				rig.insert(Items.TOTEM_OF_UNDYING, stored);
			}
			Player player = rig.wearer(rig.ring(card(RingCard.TOTEM_BACKUP)));
			play.run(rig, player);
			RingService.forget(player);
		}).thenSucceed();
	}

	private static void kill(GameTestHelper helper, Player player) {
		player.hurtServer(helper.getLevel(), player.damageSources().generic(), 1_000);
		check(helper, player.isAlive() && player.getHealth() == 1, "no totem saved the player");
	}

	/** One second of the ring's ticks. */
	private static void second(Player player) {
		for (int i = 0; i < RingSettings.UPDATE_TICKS; i++) {
			player.tickCount++;
			RingService.tick(player);
		}
	}
}
