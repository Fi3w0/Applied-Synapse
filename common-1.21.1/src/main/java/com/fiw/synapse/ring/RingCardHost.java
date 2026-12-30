package com.fiw.synapse.ring;

import com.fiw.synapse.card.CardHost;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.menu.ISubMenu;

/** The worn ring as the machine a card sits in, so that the card's own page opens from the ring screen. */
public record RingCardHost(Player player) implements CardHost {
	@Override
	public IUpgradeInventory getUpgrades() {
		WornStack worn = Rings.worn(player);
		return worn == null ? UpgradeInventories.empty() : MeRingItem.cards(worn.stack());
	}

	/** The worn ring is a copy: this one writes it back. */
	@Override
	public void setCard(int slot, ItemStack card) {
		RingContainers.cards(player).setItem(slot, card);
	}

	@Override
	public void returnToMainMenu(Player player, ISubMenu subMenu) {
		RingMenu.open(player);
	}

	@Override
	public ItemStack getMainMenuIcon() {
		return new ItemStack(RingContent.ring.get());
	}
}
