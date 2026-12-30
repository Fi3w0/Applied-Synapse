package com.fiw.synapse.neoforge.security;

import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.LogFile;
import com.fiw.synapse.security.MenuGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import appeng.api.networking.GridHelper;
import appeng.api.parts.IPartHost;
import appeng.util.Platform;

/**
 * Hands NeoForge's events to {@link GuardRules}, server side only, and runs the log file. A
 * screen that should not be open is closed the moment it opens and checked again every tick,
 * which also catches a wireless terminal coming into range of a guarded network.
 */
final class SecurityEvents {
	static void register(IEventBus bus) {
		bus.addListener(SecurityEvents::menuOpened);
		bus.addListener(SecurityEvents::serverTick);
		// Before AE2, whose own listener takes blocks and parts down with a wrench.
		bus.addListener(EventPriority.HIGHEST, SecurityEvents::rightClick);
		bus.addListener(SecurityEvents::leftClick);
		bus.addListener(SecurityEvents::broken);
		bus.addListener(SecurityEvents::placed);
		bus.addListener(ExplosionEvent.Detonate.class, event -> event.getAffectedBlocks()
				.removeIf(pos -> GuardRules.isShielded(event.getLevel(), pos)));
		bus.addListener(LivingDestroyBlockEvent.class, event -> {
			if (GuardRules.isShielded(event.getEntity().level(), event.getPos())) {
				event.setCanceled(true);
			}
		});
		bus.addListener(ServerStartedEvent.class, event -> LogFile.start(event.getServer()));
		bus.addListener(ServerStoppingEvent.class, event -> LogFile.stop());
	}

	private static void menuOpened(PlayerContainerEvent.Open event) {
		if (event.getEntity() instanceof ServerPlayer player && !MenuGuard.mayOpen(player, event.getContainer())) {
			deny(player, event.getContainer());
		}
	}

	private static void serverTick(ServerTickEvent.Post event) {
		for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
			if (player.containerMenu == player.inventoryMenu) {
				continue;
			}
			if (!MenuGuard.mayOpen(player, player.containerMenu)) {
				deny(player, player.containerMenu);
			} else if (!MenuGuard.onUsableDevice(player, player.containerMenu)) {
				player.closeContainer();
			}
		}
		LogFile.tick();
	}

	private static void deny(ServerPlayer player, AbstractContainerMenu menu) {
		var guard = MenuGuard.guardOf(menu);
		player.closeContainer();
		player.displayClientMessage(GuardRules.denied(guard), true);
	}

	private static void rightClick(PlayerInteractEvent.RightClickBlock event) {
		Player player = event.getEntity();
		Level level = event.getLevel();
		if (level.isClientSide()) {
			return;
		}
		BlockPos pos = event.getPos();
		var guard = GuardRules.guardAt(level, pos);
		if (guard != null && guard.isGuarded()) {
			guard.station().seen(player);
		}
		boolean allowed = GuardRules.mayUse(player, level, pos, event.getHitVec().getLocation(), event.getItemStack());
		if (allowed && GuardRules.placesDevice(event.getItemStack())) {
			// Ask AE2 for the real placement pos: handles cable buses, replaceable blocks and Ctrl-inverted clicks.
			allowed = GuardRules.mayPlacePart(player, level, event.getItemStack(), pos, event.getFace(),
					event.getHitVec().getLocation());
		}
		if (!allowed) {
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.FAIL);
			player.displayClientMessage(GuardRules.denied(GuardRules.guardAt(level, pos)), true);
		}
	}

	/** AE2 asks with this event before a left click on a part, which takes items out of a Conversion Monitor. */
	private static void leftClick(PlayerInteractEvent.LeftClickBlock event) {
		Player player = event.getEntity();
		Level level = event.getLevel();
		if (!level.isClientSide() && level.getBlockEntity(event.getPos()) instanceof IPartHost
				&& !GuardRules.mayBreak(player, level, event.getPos())) {
			event.setCanceled(true);
			player.displayClientMessage(GuardRules.denied(GuardRules.guardAt(level, event.getPos())), true);
		}
	}

	private static void broken(BreakEvent event) {
		Player player = event.getPlayer();
		if (!event.getLevel().isClientSide() && !GuardRules.mayBreak(player, (Level) event.getLevel(), event.getPos())) {
			event.setCanceled(true);
			player.displayClientMessage(GuardRules.denied(GuardRules.guardAt((Level) event.getLevel(), event.getPos())), true);
		}
	}

	private static void placed(BlockEvent.EntityPlaceEvent event) {
		if (!(event.getEntity() instanceof Player player) || !(event.getLevel() instanceof Level level)
				|| level.isClientSide()) {
			return;
		}
		if ((GridHelper.getNodeHost(level, event.getPos()) != null || movesItems(level, event.getPos()))
				&& !GuardRules.mayPlaceAt(player, level, event.getPos())) {
			event.setCanceled(true);
			player.displayClientMessage(GuardRules.denied(null), true);
		}
	}

	/** Hoppers, droppers, chests and pipes: whatever others can take items from or that may take items itself. */
	private static boolean movesItems(Level level, BlockPos pos) {
		if (level.getBlockEntity(pos) == null) {
			return false;
		}
		for (Direction side : Platform.DIRECTIONS_WITH_NULL) {
			if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side) != null) {
				return true;
			}
		}
		return false;
	}

	private SecurityEvents() {
	}
}
