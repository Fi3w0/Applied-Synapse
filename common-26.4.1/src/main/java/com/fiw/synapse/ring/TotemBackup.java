package com.fiw.synapse.ring;

import com.fiw.synapse.milestone.Milestone;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;

/**
 * Totem backup card: after a totem saves the player, a new one from the network goes into the
 * offhand, or back into the slot of the used one when the offhand holds something. The card then
 * waits out a long cooldown. A totem used meanwhile, or out of reach, is replaced once it can be.
 */
public final class TotemBackup {
	private TotemBackup() {
	}

	/**
	 * Tries to replace the totem used from an inventory slot. Returns whether the matter is settled:
	 * replaced, or nothing to do. False means to try again later.
	 */
	static boolean replace(Player player, int usedSlot) {
		WornStack worn = Rings.worn(player);
		if (!RingNetwork.canAct(player) || worn == null || !MeRingItem.active(worn.stack(), RingCard.TOTEM_BACKUP)) {
			return true;
		}
		var inventory = player.getInventory();
		// Another of a stack, or one the player put there.
		if (inventory.getItem(usedSlot).has(DataComponents.DEATH_PROTECTION)
				|| player.getOffhandItem().has(DataComponents.DEATH_PROTECTION)) {
			return true;
		}
		int slot = player.getOffhandItem().isEmpty() ? Inventory.SLOT_OFFHAND : usedSlot;
		if (!inventory.getItem(slot).isEmpty() || cooldownLeft(player) > 0) {
			return false;
		}
		RingNetwork network = RingNetwork.connect(player);
		var settings = RingContent.settings.get();
		if (network == null || network.take(AEItemKey.of(Items.TOTEM_OF_UNDYING), 1, settings.totemEnergy()) != 1) {
			return false;
		}
		inventory.setItem(slot, new ItemStack(Items.TOTEM_OF_UNDYING));
		RingContent.totemReady.set(player, player.level().getGameTime() + settings.totemCooldown());
		showCooldown(player);
		network.fired();
		Milestone.TOTEM_BACKUP.reach(player);
		return true;
	}

	/** Minecraft forgets item cooldowns when a player logs out or dies; the card's sweep starts again here. */
	static void showCooldown(Player player) {
		int left = cooldownLeft(player);
		if (left > 0) {
			player.getCooldowns().addCooldown(new ItemStack(RingContent.card(RingCard.TOTEM_BACKUP)), left);
		}
	}

	/**
	 * Never more than a full cooldown, whatever was saved or changed in the config since. A time
	 * further ahead is cut to that, or the card would show a full cooldown until it came.
	 */
	private static int cooldownLeft(Player player) {
		long now = player.level().getGameTime();
		int cooldown = RingContent.settings.get().totemCooldown();
		if (RingContent.totemReady.get(player) > now + cooldown) {
			RingContent.totemReady.set(player, now + cooldown);
		}
		return (int) (Math.max(now, RingContent.totemReady.get(player)) - now);
	}
}
