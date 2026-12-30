package com.fiw.synapse.forge.ring;

import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraft.server.MinecraftServer;
import com.fiw.synapse.ring.terminal.RingTerminal;
import com.fiw.synapse.ring.ArrowSupply;
import com.fiw.synapse.ring.Overflow;
import com.fiw.synapse.ring.RingDeath;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.TeamMarks;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingGetProjectileEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/** Game events the ring listens to. Each one hands over to the ring code in common. */
final class RingEvents {
	static void register() {
		var bus = MinecraftForge.EVENT_BUS;
		bus.addListener((TickEvent.PlayerTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END && !event.player.level().isClientSide()) {
				RingService.tick(event.player);
			}
		});
		// What a terminal in the ring changed goes onto the ring before anything moves or saves it.
		bus.addListener((TickEvent.ServerTickEvent event) -> {
			if (event.phase == TickEvent.Phase.START) {
				settleAll(event.getServer());
			}
		});
		bus.addListener((ServerStoppingEvent event) -> settleAll(event.getServer()));
		bus.addListener((PlayerContainerEvent.Close event) -> RingTerminal.settle(event.getEntity()));
		bus.addListener(EventPriority.HIGHEST, (LivingDeathEvent event) -> {
			if (event.getEntity() instanceof Player player) {
				RingDeath.begins(player);
			}
		});
		bus.addListener(EventPriority.LOWEST, true, (LivingDeathEvent event) -> {
			if (event.isCanceled() && event.getEntity() instanceof Player player) {
				RingDeath.calledOff(player);
			}
		});
		bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
			RingTerminal.settle(event.getEntity());
			RingService.forget(event.getEntity());
		});
		bus.addListener((ServerStoppedEvent event) -> TeamMarks.clear());
		bus.addListener((LivingGetProjectileEvent event) -> {
			if (event.getEntity() instanceof Player player && event.getProjectileItemStack().isEmpty()) {
				ItemStack arrow = ArrowSupply.supply(player, event.getProjectileWeaponItemStack());
				if (!arrow.isEmpty()) {
					event.setProjectileItemStack(arrow);
				}
			}
		});
		bus.addListener(EventPriority.LOWEST, (LivingUseTotemEvent event) -> {
			if (!event.isCanceled() && event.getEntity() instanceof Player player) {
				RingService.totemUsed(player, event.getHandHolding());
			}
		});
		bus.addListener(EventPriority.LOWEST, (EntityItemPickupEvent event) -> {
			if (!event.isCanceled() && Overflow.mayPickUp(event.getEntity(), event.getItem())
					&& Overflow.pickUp(event.getEntity(), event.getItem())) {
				event.setCanceled(true);
			}
		});
		// Before any grave mod collects what falls.
		bus.addListener(EventPriority.HIGHEST, RingEvents::dropRingSlot);
	}

	private static void settleAll(MinecraftServer server) {
		server.getPlayerList().getPlayers().forEach(RingTerminal::settle);
	}

	private static void dropRingSlot(LivingDropsEvent event) {
		if (!(event.getEntity() instanceof Player player)) {
			return;
		}
		ItemStack ring = RingDeath.takeForDrop(player);
		if (!ring.isEmpty() && !EnchantmentHelper.hasVanishingCurse(ring)) {
			event.getDrops().add(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), ring));
		}
	}

	private RingEvents() {
	}
}
