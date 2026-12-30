package com.fiw.synapse.card;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/** The Regulator Card screen's server half: one number, stored on the card. */
public final class RegulatorMenu extends HeldCardMenu {
	public RegulatorMenu(int containerId, Inventory inventory) {
		this(CardContent.regulatorMenu.get(), containerId, inventory, null);
	}

	/** For the card installed in a machine. */
	public RegulatorMenu(MenuType<?> type, int containerId, Inventory inventory, @Nullable CardHost machine) {
		super(type, containerId, inventory, CardContent.regulator, machine);
		createPlayerInventorySlots(inventory);
		addInstalledCard();
	}

	public int limit() {
		return RegulatorCardItem.limit(held());
	}

	/** Server side: a number from the screen. */
	public void apply(int value) {
		if (!held().isEmpty()) {
			edit(card -> RegulatorCardItem.setLimit(card, value));
		}
	}
}
