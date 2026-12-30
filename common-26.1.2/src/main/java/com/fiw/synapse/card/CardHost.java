package com.fiw.synapse.card;

import net.minecraft.world.item.ItemStack;

import appeng.api.storage.ISubMenuHost;
import appeng.api.upgrades.IUpgradeableObject;

/** A machine whose installed cards can be set from its own screen, without taking them out. */
public interface CardHost extends IUpgradeableObject, ISubMenuHost {
	/** Server side: puts the changed card back into the slot it is in. */
	default void setCard(int slot, ItemStack card) {
		getUpgrades().setItemDirect(slot, card);
	}
}
