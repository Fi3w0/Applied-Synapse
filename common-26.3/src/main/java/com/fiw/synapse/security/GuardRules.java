package com.fiw.synapse.security;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.community.CommunityTerminalPart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.blockentity.storage.IOPortBlockEntity;
import appeng.parts.PartPlacement;
import appeng.util.InteractionUtil;
import appeng.util.Platform;

/**
 * The checks behind the guard in the world, all on the server: who may use or break a network's
 * blocks and place devices against it. {@link MenuGuard} has those for screens. The loader module
 * calls these from its events. A network without a Security Station allows everything.
 */
public final class GuardRules {
	private GuardRules() {
	}

	/** Server operators may open and break any Security Station. */
	public static boolean isAdmin(Player player) {
		return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	/** Right-click on a block of a guarded network. Strangers may only use a Community Terminal. */
	public static boolean mayUse(Player player, Level level, BlockPos pos, Vec3 hit, ItemStack held) {
		NetworkGuard guard = guardAt(level, pos);
		if (guard == null || guard.mayUse(player.getUUID())) {
			return true;
		}
		if (level.getBlockEntity(pos) instanceof SecurityStationBlockEntity station) {
			// Empty hand opens the station for operators or shows the "not owner" message; tools stay blocked.
			return station.mayManage(player) || !isTool(held);
		}
		if (guard.isLockdown()) {
			return false;
		}
		return level.getBlockEntity(pos) instanceof IPartHost host
				&& host.selectPartWorld(hit).part instanceof CommunityTerminalPart
				&& !isTool(held);
	}

	/** The station breaks only for its owner and server operators; other blocks follow the trust list. */
	public static boolean mayBreak(Player player, Level level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof SecurityStationBlockEntity station) {
			return station.trust() == null || station.mayManage(player);
		}
		NetworkGuard guard = guardAt(level, pos);
		return guard == null || guard.mayUse(player.getUUID());
	}

	/**
	 * Strangers may not place a device at or next to a guarded network's blocks. This keeps
	 * their buses away from its interfaces and machines; links through cables are cut by
	 * {@link NetworkGuardService} anyway.
	 */
	public static boolean mayPlaceAt(Player player, Level level, BlockPos pos) {
		if (mayUseAt(player, level, pos)) {
			for (Direction side : Direction.values()) {
				if (!mayUseAt(player, level, pos.relative(side))) {
					return false;
				}
			}
			return true;
		}
		return false;
	}

	/** Whether placing a cable part for this click lands on or next to a guarded network. */
	public static boolean mayPlacePart(Player player, Level level, ItemStack held, BlockPos pos, Direction face,
			Vec3 hit) {
		PartPlacement.Placement placement = PartPlacement.getPartPlacement(player, level,
				SecurityContent.placedPart.apply(held), pos, face, hit);
		if (placement != null) {
			return mayPlaceAt(player, level, placement.pos());
		}
		BlockPos target = GridHelper.getNodeHost(level, pos) != null ? pos : pos.relative(face);
		return mayPlaceAt(player, level, target);
	}

	/** A guarded network's blocks survive explosions and mobs, so nobody blows a drive open for its cells. */
	public static boolean isShielded(Level level, BlockPos pos) {
		return guardAt(level, pos) != null;
	}

	/** Nobody knows who sent a hopper minecart, so none takes cells out of a guarded drive, ME Chest or IO Port. */
	public static boolean mayCartTake(Level level, BlockPos pos) {
		var entity = level.getBlockEntity(pos);
		return !(entity instanceof IChestOrDrive || entity instanceof IOPortBlockEntity) || guardAt(level, pos) == null;
	}

	/** Whether placing this item can add a device to a network. */
	public static boolean placesDevice(ItemStack stack) {
		return SecurityContent.placedPart.apply(stack).getItem() instanceof IPartItem<?>;
	}

	public static Component denied(@Nullable NetworkGuard guard) {
		SecurityStationBlockEntity station = guard == null ? null : guard.station();
		if (station == null) {
			return Component.translatable("message.applied_synapse.security.denied_any");
		}
		if (station.isLockdown()) {
			return Component.translatable("message.applied_synapse.security.lockdown_denied",
					station.trust().ownerName());
		}
		return Component.translatable("message.applied_synapse.security.denied", station.trust().ownerName());
	}

	@Nullable
	public static NetworkGuard guardAt(Level level, BlockPos pos) {
		IInWorldGridNodeHost host = GridHelper.getNodeHost(level, pos);
		if (host == null) {
			return null;
		}
		if (host instanceof IPartHost partHost) {
			for (Direction side : Platform.DIRECTIONS_WITH_NULL) {
				IPart part = partHost.getPart(side);
				NetworkGuard guard = part == null ? null : guardOf(part.getGridNode());
				if (guard != null && guard.isGuarded()) {
					return guard;
				}
			}
			return null;
		}
		for (Direction side : Direction.values()) {
			NetworkGuard guard = guardOf(host.getGridNode(side));
			if (guard != null && guard.isGuarded()) {
				return guard;
			}
		}
		return null;
	}

	@Nullable
	public static NetworkGuard guardOf(@Nullable IGridNode node) {
		if (node == null) {
			return null;
		}
		try {
			IGrid grid = node.getGrid();
			return grid == null ? null : NetworkGuard.of(grid);
		} catch (IllegalStateException destroyed) {
			// AE2 throws for a node that was destroyed this tick.
			return null;
		}
	}

	private static boolean mayUseAt(Player player, Level level, BlockPos pos) {
		NetworkGuard guard = guardAt(level, pos);
		return guard == null || guard.mayUse(player.getUUID());
	}

	/** Wrenches and anything from AE2, its add-ons or this mod: they can take parts off or change them. */
	private static boolean isTool(ItemStack held) {
		if (held.isEmpty()) {
			return false;
		}
		String namespace = BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace();
		return InteractionUtil.canWrenchDisassemble(held) || namespace.equals("ae2") || namespace.equals(AppliedSynapse.MOD_ID)
				|| SecurityContent.ae2Addons.contains(namespace) || held.getItem() instanceof IPartItem<?>;
	}
}
