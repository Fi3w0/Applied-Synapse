package com.fiw.synapse.fabric.security;

import com.fiw.synapse.fabric.Guards;
import com.fiw.synapse.fabric.Placing;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.LogFile;
import com.fiw.synapse.security.MenuGuard;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.networking.GridHelper;
import appeng.api.parts.IPartHost;

/**
 * Hands Fabric's events to {@link GuardRules}, server side only, and runs the log file. A
 * screen that should not be open is closed the moment it opens and checked again every tick,
 * which also catches a wireless terminal coming into range of a guarded network.
 */
public final class SecurityEvents {
	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SecurityEvents::serverTick);
		UseBlockCallback.EVENT.register(Guards.GUARD, SecurityEvents::rightClick);
		AttackBlockCallback.EVENT.register(Guards.GUARD, SecurityEvents::leftClick);
		PlayerBlockBreakEvents.BEFORE.register(Guards.GUARD, (level, player, pos, state, entity) -> mayBreak(player, level, pos));
		Placing.rule(SecurityEvents::mayStay);
		ServerLifecycleEvents.SERVER_STARTED.register(LogFile::start);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> LogFile.stop());
	}

	/** Called when a player's menu has opened. */
	public static void menuOpened(ServerPlayer player) {
		if (player.containerMenu != player.inventoryMenu && !MenuGuard.mayOpen(player, player.containerMenu)) {
			deny(player, player.containerMenu);
		}
	}

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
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

	private static InteractionResult rightClick(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide()) {
			return InteractionResult.PASS;
		}
		BlockPos pos = hit.getBlockPos();
		ItemStack held = player.getItemInHand(hand);
		var guard = GuardRules.guardAt(level, pos);
		if (guard != null && guard.isGuarded()) {
			guard.station().seen(player);
		}
		boolean allowed = GuardRules.mayUse(player, level, pos, hit.getLocation(), held);
		if (allowed && GuardRules.placesDevice(held)) {
			// Ask AE2 for the real placement pos: handles cable buses, replaceable blocks and Ctrl-inverted clicks.
			allowed = GuardRules.mayPlacePart(player, level, held, pos, hit.getDirection(), hit.getLocation());
		}
		if (allowed) {
			return InteractionResult.PASS;
		}
		player.displayClientMessage(GuardRules.denied(GuardRules.guardAt(level, pos)), true);
		return InteractionResult.FAIL;
	}

	/** AE2 takes items out of a Conversion Monitor on a left click on the part, before anything breaks. */
	private static InteractionResult leftClick(Player player, Level level, InteractionHand hand, BlockPos pos, Direction side) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof IPartHost && !mayBreak(player, level, pos)) {
			return InteractionResult.FAIL;
		}
		return InteractionResult.PASS;
	}

	private static boolean mayBreak(Player player, Level level, BlockPos pos) {
		if (level.isClientSide() || GuardRules.mayBreak(player, level, pos)) {
			return true;
		}
		player.displayClientMessage(GuardRules.denied(GuardRules.guardAt(level, pos)), true);
		return false;
	}

	private static boolean mayStay(ServerPlayer player, BlockPos pos) {
		Level level = player.level();
		if ((GridHelper.getNodeHost(level, pos) == null && !movesItems(level, pos)) || GuardRules.mayPlaceAt(player, level, pos)) {
			return true;
		}
		player.displayClientMessage(GuardRules.denied(null), true);
		return false;
	}

	/** Hoppers, droppers, chests and pipes: whatever others can take items from or that may take items itself. */
	private static boolean movesItems(Level level, BlockPos pos) {
		if (level.getBlockEntity(pos) == null) {
			return false;
		}
		for (Direction side : Direction.values()) {
			if (ItemStorage.SIDED.find(level, pos, side) != null) {
				return true;
			}
		}
		return false;
	}

	private SecurityEvents() {
	}
}
