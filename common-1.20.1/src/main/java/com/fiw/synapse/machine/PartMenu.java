package com.fiw.synapse.machine;

import com.fiw.synapse.security.MenuGuard;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;

import appeng.parts.AEBasePart;

/**
 * The screen of one of our cable parts. AE2 keeps a part's menu open at any distance and for
 * spectators; ours closes, also when an admin turns the part off or a Security Station shuts the player out.
 */
public abstract class PartMenu<P extends AEBasePart> extends CheckedMenu {
	protected final P part;

	protected PartMenu(MenuType<?> type, int id, Inventory inventory, P part) {
		super(type, id, inventory, part);
		this.part = part;
	}

	@Override
	public boolean stillValid(Player player) {
		return super.stillValid(player) && MenuGuard.isUsable(part, player, this);
	}
}
