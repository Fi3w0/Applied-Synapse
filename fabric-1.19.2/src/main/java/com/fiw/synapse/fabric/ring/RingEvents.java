package com.fiw.synapse.fabric.ring;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import com.fiw.synapse.ring.terminal.RingTerminal;
import com.fiw.synapse.fabric.PlayerTicks;
import com.fiw.synapse.ring.RingDeath;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.TeamMarks;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Game events the ring listens to. The ones Fabric has no event for come from the mixins. */
public final class RingEvents {
	static void register() {
		PlayerTicks.each(RingService::tick);
		// What a terminal in the ring changed goes onto the ring before anything moves or saves it.
		ServerTickEvents.START_SERVER_TICK.register(RingEvents::settleAll);
		ServerLifecycleEvents.SERVER_STOPPING.register(RingEvents::settleAll);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			RingTerminal.settle(handler.player);
			RingService.forget(handler.player);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TeamMarks.clear());
	}

	private static void settleAll(MinecraftServer server) {
		server.getPlayerList().getPlayers().forEach(RingTerminal::settle);
	}

	/** A ring the inventory had no room for falls with it when a player dies without keepInventory. */
	public static void dropRingSlot(Player player) {
		ItemStack ring = RingDeath.takeForDrop(player);
		if (!ring.isEmpty() && !EnchantmentHelper.hasVanishingCurse(ring)) {
			player.drop(ring, true, false);
		}
	}

	private RingEvents() {
	}
}
