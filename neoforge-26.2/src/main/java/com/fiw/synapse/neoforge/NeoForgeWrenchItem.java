package com.fiw.synapse.neoforge;

import com.fiw.synapse.wrench.SynapseWrenchItem;

import net.minecraft.world.item.ItemInstance;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/** Tells NeoForge that the Synapse Wrench strips and scrapes like an axe. */
final class NeoForgeWrenchItem extends SynapseWrenchItem {
	NeoForgeWrenchItem(Properties properties) {
		super(properties);
	}

	@Override
	public boolean canPerformAction(ItemInstance stack, ItemAbility ability) {
		return ItemAbilities.DEFAULT_AXE_ACTIONS.contains(ability) || super.canPerformAction(stack, ability);
	}
}
