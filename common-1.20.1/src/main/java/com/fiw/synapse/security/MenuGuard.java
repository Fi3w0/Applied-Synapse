package com.fiw.synapse.security;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunitySettingsMenu;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.machine.NetworkBlockEntity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.networking.security.IActionHost;
import appeng.api.parts.IPartHost;
import appeng.menu.AEBaseMenu;
import appeng.menu.me.common.MEStorageMenu;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.parts.AEBasePart;

/**
 * The checks behind the guard for open screens: who may open one on a guarded network, and whether
 * the device behind it can still be used. {@link GuardRules} has those for the world.
 */
public final class MenuGuard {
	private MenuGuard() {
	}

	/**
	 * Whether the player may keep this menu open. Covers every AE2-style screen (AE2's own and
	 * add-ons built on its menus) whose host is on a guarded network: terminals, wireless
	 * terminals, pattern encoding, drives, interfaces and the like. A Community Terminal's own
	 * screens are open to everyone, its settings to its managers; any other screen on it (the
	 * crafting status can cancel every job) follows the trust list. A {@link GuardedMenu} follows
	 * the trust list too.
	 */
	public static boolean mayOpen(Player player, AbstractContainerMenu menu) {
		if (menu instanceof GuardedMenu) {
			NetworkGuard guard = guardOf(menu);
			return guard == null || guard.mayUse(player.getUUID());
		}
		if (!(menu instanceof AEBaseMenu aeMenu)) {
			return true;
		}
		NetworkGuard guard = guardOf(menu);
		if (guard != null && guard.isLockdown()) {
			return guard.isOwner(player.getUUID());
		}
		Object target = aeMenu.getTarget();
		if (target instanceof CommunityTerminalPart terminal) {
			if (menu instanceof MEStorageMenu && !(menu instanceof CommunityTerminalMenu)) {
				// Only a forged packet asks for AE2's plain terminal here; it lists what is not public.
				return false;
			}
			if (menu instanceof CommunitySettingsMenu) {
				return terminal.mayManage(player);
			}
			if (menu instanceof CommunityTerminalMenu || menu instanceof CommunityLogMenu
					|| menu instanceof CraftAmountMenu || menu instanceof CraftConfirmMenu) {
				return true;
			}
		}
		return guard == null || guard.mayUse(player.getUUID());
	}

	/** The guard of the network a menu's host is on, for AE2-style menus and {@link GuardedMenu}s. */
	@Nullable
	public static NetworkGuard guardOf(AbstractContainerMenu menu) {
		if (menu instanceof GuardedMenu guarded) {
			return GuardRules.guardOf(guarded.guardNode());
		}
		if (menu instanceof AEBaseMenu aeMenu && aeMenu.getTarget() instanceof IActionHost host) {
			return GuardRules.guardOf(host.getActionableNode());
		}
		return null;
	}

	/**
	 * Whether a player may keep a screen of this cable part open: alive and in reach, the part still there,
	 * not switched off by an admin, and let in by the Security Station. AE2's own {@link AEBaseMenu#stillValid}
	 * only reads a flag and looks at neither distance nor dimension.
	 */
	public static boolean isUsable(AEBasePart part, Player player, AEBaseMenu menu) {
		IPartHost host = part.getHost();
		if (!player.isAlive() || player.isSpectator() || host == null || !host.isInWorld()
				|| host.getPart(part.getSide()) != part) {
			return false;
		}
		BlockEntity cable = host.getBlockEntity();
		return cable != null && cable.getLevel() == player.level() && Container.stillValidBlockEntity(cable, player)
				&& (player.level().isClientSide() || FeatureToggleManager.isItemEnabled(part.getPartItem().asItem()))
				&& mayOpen(player, menu);
	}

	/**
	 * Whether a screen on one of this mod's devices may stay open. Our own screens check this
	 * themselves; AE2's screens on our devices (priority, crafting amount and status) do not look
	 * at reach, spectators or the admin toggles, so the server tick asks here for all of them.
	 */
	public static boolean onUsableDevice(Player player, AbstractContainerMenu menu) {
		if (!(menu instanceof AEBaseMenu aeMenu)) {
			return true;
		}
		Object target = aeMenu.getTarget();
		if (target instanceof NetworkBlockEntity machine) {
			return machine.isUsableBy(player);
		}
		if (target instanceof AEBasePart part && isOurs(part)) {
			return isUsable(part, player, aeMenu);
		}
		return true;
	}

	private static boolean isOurs(AEBasePart part) {
		return BuiltInRegistries.ITEM.getKey(part.getPartItem().asItem()).getNamespace().equals(AppliedSynapse.MOD_ID);
	}

	/**
	 * Whether a click in AE2's own terminal and crafting screens still counts. They close a tick after their
	 * player lost access, and a packet can come before that.
	 */
	public static boolean mayAct(Player player, AEBaseMenu menu) {
		return player.isAlive() && !player.isSpectator() && mayOpen(player, menu) && onUsableDevice(player, menu);
	}

	/** Guards AE2's {@code swapSlotContents}: checks menu validity and both slot indices. */
	public static boolean canSwapSlots(AbstractContainerMenu menu, Player player, int slotA, int slotB) {
		return menu.stillValid(player) && slotA >= 0 && slotA < menu.slots.size()
				&& slotB >= 0 && slotB < menu.slots.size();
	}

	/** Closes any open AE2-style menus on {@code guard}'s network that their viewer may no longer use. */
	public static void evictOpenScreens(@Nullable MinecraftServer server, @Nullable NetworkGuard guard) {
		if (server == null || guard == null) {
			return;
		}
		for (ServerPlayer other : server.getPlayerList().getPlayers()) {
			if (other.containerMenu != other.inventoryMenu
					&& guardOf(other.containerMenu) == guard
					&& !mayOpen(other, other.containerMenu)) {
				other.closeContainer();
				other.displayClientMessage(GuardRules.denied(guard), true);
			}
		}
	}
}
