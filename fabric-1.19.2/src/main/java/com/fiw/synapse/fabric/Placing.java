package com.fiw.synapse.fabric;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;

/** Asks whether a block a player has just placed may stay. Fabric has no event of its own for that. */
public final class Placing {
	@FunctionalInterface
	public interface Rule {
		/** Answers false when the block has to go again, having told the player why. */
		boolean mayStay(ServerPlayer player, BlockPos pos);
	}

	private static final List<Rule> RULES = new ArrayList<>();

	public static void rule(Rule rule) {
		RULES.add(rule);
	}

	public static boolean mayStay(ServerPlayer player, BlockPos pos) {
		return RULES.stream().allMatch(rule -> rule.mayStay(player, pos));
	}

	/** Asks the mods that watch clicks on blocks, claims among them, as if the player held this item. */
	public static boolean mayUse(Player player, UseOnContext use) {
		var inventory = player.getInventory();
		ItemStack held = inventory.getSelected();
		inventory.setItem(inventory.selected, use.getItemInHand());
		try {
			var hit = new BlockHitResult(use.getClickLocation(), use.getClickedFace(), use.getClickedPos(), use.isInside());
			return UseBlockCallback.EVENT.invoker().interact(player, use.getLevel(), use.getHand(), hit) == InteractionResult.PASS;
		} finally {
			inventory.setItem(inventory.selected, held);
		}
	}

	private Placing() {
	}
}
