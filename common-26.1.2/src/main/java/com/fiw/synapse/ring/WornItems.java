package com.fiw.synapse.ring;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** One place a player wears items: the ring slot, or Curios when it is installed. */
public interface WornItems {
	/** Copies of the worn stacks that match, in slot order. */
	List<WornStack> find(Player player, Predicate<ItemStack> which);
}
