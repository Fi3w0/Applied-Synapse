package com.fiw.synapse.neoforge.ring;

import com.fiw.synapse.ring.ArrowSupply;
import com.fiw.synapse.ring.Overflow;
import com.fiw.synapse.ring.RingDeath;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.TeamMarks;
import com.fiw.synapse.ring.terminal.RingTerminal;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.common.util.TriState;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Game events the ring listens to. Each one hands over to the ring code in common. */
final class RingEvents {
	static void register() {
		var bus = NeoForge.EVENT_BUS;
		bus.addListener(PlayerTickEvent.Post.class, event -> {
			if (!event.getEntity().level().isClientSide()) {
				RingService.tick(event.getEntity());
			}
		});
		// What a terminal in the ring changed goes onto the ring before anything moves or saves it.
		bus.addListener(ServerTickEvent.Pre.class, event -> settleAll(event.getServer()));
		bus.addListener(ServerStoppingEvent.class, event -> settleAll(event.getServer()));
		bus.addListener(PlayerContainerEvent.Close.class, event -> RingTerminal.settle(event.getEntity()));
		bus.addListener(EventPriority.HIGHEST, LivingDeathEvent.class, event -> {
			if (event.getEntity() instanceof Player player) {
				RingDeath.begins(player);
			}
		});
		bus.addListener(EventPriority.LOWEST, true, LivingDeathEvent.class, event -> {
			if (event.isCanceled() && event.getEntity() instanceof Player player) {
				RingDeath.calledOff(player);
			}
		});
		bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
			RingTerminal.settle(event.getEntity());
			RingService.forget(event.getEntity());
		});
		bus.addListener(ServerStoppedEvent.class, event -> TeamMarks.clear());
		bus.addListener(LivingGetProjectileEvent.class, event -> {
			if (event.getEntity() instanceof Player player && event.getProjectileItemStack().isEmpty()) {
				ItemStack arrow = ArrowSupply.supply(player, event.getProjectileWeaponItemStack());
				if (!arrow.isEmpty()) {
					event.setProjectileItemStack(arrow);
				}
			}
		});
		bus.addListener(EventPriority.LOWEST, LivingUseTotemEvent.class, event -> {
			if (!event.isCanceled() && event.getEntity() instanceof Player player) {
				RingService.totemUsed(player, event.getHandHolding());
			}
		});
		bus.addListener(EventPriority.LOWEST, ItemEntityPickupEvent.Pre.class, event -> {
			if (event.canPickup().isTrue()
					|| event.canPickup().isDefault() && Overflow.mayPickUp(event.getPlayer(), event.getItemEntity())) {
				if (Overflow.pickUp(event.getPlayer(), event.getItemEntity())) {
					event.setCanPickup(TriState.FALSE);
				}
			}
		});
		// Before any grave mod collects what falls.
		bus.addListener(EventPriority.HIGHEST, LivingDropsEvent.class, RingEvents::dropRingSlot);
	}

	private static void settleAll(MinecraftServer server) {
		server.getPlayerList().getPlayers().forEach(RingTerminal::settle);
	}

	/** A ring the inventory had no room for falls with it, unless the world keeps inventories. */
	private static void dropRingSlot(LivingDropsEvent event) {
		if (!(event.getEntity() instanceof Player player)) {
			return;
		}
		ItemStack ring = RingDeath.takeForDrop(player);
		if (!ring.isEmpty() && !EnchantmentHelper.has(ring, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
			event.getDrops().add(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), ring));
		}
	}

	private RingEvents() {
	}
}
