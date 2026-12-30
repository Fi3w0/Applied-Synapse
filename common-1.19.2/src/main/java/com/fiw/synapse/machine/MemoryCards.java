package com.fiw.synapse.machine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.implementations.items.IMemoryCard;
import appeng.api.implementations.items.MemoryCardMessages;
import appeng.items.tools.MemoryCardItem;
import appeng.util.InteractionUtil;

/** AE2's Memory Card on our blocks. AE2 does this itself for parts and for its own blocks only. */
public final class MemoryCards {
	/** A block entity whose settings go on the card. What AE2 knows how to copy, such as upgrades, needs no code. */
	public interface Source {
		default void copySettings(CompoundTag settings) {
			MemoryCardItem.exportGenericSettings(this, settings);
		}

		/** Takes the settings from the card and tells the player what came of it. */
		default void pasteSettings(ItemStack stack, IMemoryCard card, Player player) {
			MemoryCardItem.importGenericSettingsAndNotify(this, card.getData(stack), player);
		}
	}

	private MemoryCards() {
	}

	/** Server side: sneaking copies the machine's settings in place of what the card held, a plain click pastes them. */
	static void use(ItemStack stack, IMemoryCard card, Player player, Source machine, String nameKey) {
		if (!InteractionUtil.isInAlternateUseMode(player)) {
			machine.pasteSettings(stack, card, player);
			return;
		}
		CompoundTag settings = new CompoundTag();
		machine.copySettings(settings);
		card.setMemoryCardContents(stack, nameKey, settings);
		card.notifyUser(player, MemoryCardMessages.SETTINGS_SAVED);
	}
}
