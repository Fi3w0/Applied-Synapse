package com.fiw.synapse.ring;

import appeng.api.networking.security.IActionHost;
import appeng.api.networking.IGridNode;
import appeng.api.features.Locatables;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.security.NetworkGuard;

import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;

/**
 * The ring's link to its network. Like AE2's wireless terminal: linked in AE2's Security
 * Terminal, and working only within range of an active access point of that network, in the
 * same dimension, unless an add-on lets AE2's terminals reach further ({@link TerminalReach}) or
 * the ring has a Signal Card.
 *
 * @param bySignal online only thanks to the Signal Card, which costs energy
 */
public record RingLink(RingStatus status, @Nullable IGrid grid, boolean bySignal) {
	private RingLink(RingStatus status, @Nullable IGrid grid) {
		this(status, grid, false);
	}

	private static final String KEY = "gridKey";
	private static final RingLink UNLINKED = new RingLink(RingStatus.UNLINKED, null);
	private static final RingLink NO_NETWORK = new RingLink(RingStatus.NO_NETWORK, null);

	/** Remembers the AE2 Security Terminal a ring was put in, the way AE2's wireless terminals do. */
	public static void link(ItemStack ring, long securityKey) {
		ring.getOrCreateTag().putLong(KEY, securityKey);
	}

	public static void unlink(ItemStack ring) {
		if (ring.hasTag()) {
			ring.getTag().remove(KEY);
		}
	}

	public static boolean isLinked(ItemStack ring) {
		return ring.hasTag() && ring.getTag().contains(KEY, Tag.TAG_LONG);
	}

	/** Where the linked Security Terminal stands. Null on the client, and while the terminal is not loaded. */
	@Nullable
	public static GlobalPos target(Level level, ItemStack ring) {
		if (!isLinked(ring)) {
			return null;
		}
		IActionHost terminal = Locatables.securityStations().get(level, ring.getTag().getLong(KEY));
		return terminal instanceof BlockEntity block && block.getLevel() != null
				? GlobalPos.of(block.getLevel().dimension(), block.getBlockPos()) : null;
	}

	public static RingLink check(Player player, ItemStack ring) {
		if (!isLinked(ring)) {
			return UNLINKED;
		}
		GlobalPos target = target(player.level, ring);
		IGrid grid = target == null ? null : grid(player, target);
		if (grid == null) {
			return NO_NETWORK;
		}
		NetworkGuard guard = NetworkGuard.of(grid);
		if (guard != null && !guard.mayUse(player.getUUID())) {
			return NO_NETWORK;
		}
		List<IWirelessAccessPoint> tooFar = new ArrayList<>();
		for (Class<?> type : grid.getMachineClasses()) {
			if (!IWirelessAccessPoint.class.isAssignableFrom(type)) {
				continue;
			}
			for (Object accessPoint : grid.getMachines(type)) {
				if (inRange(player, (IWirelessAccessPoint) accessPoint)) {
					return new RingLink(RingStatus.ONLINE, grid);
				}
				tooFar.add((IWirelessAccessPoint) accessPoint);
			}
		}
		if (TerminalReach.any(player, tooFar)) {
			return new RingLink(RingStatus.ONLINE, grid);
		}
		boolean signal = MeRingItem.signal(ring) && tooFar.stream().anyMatch(IWirelessAccessPoint::isActive);
		return new RingLink(signal ? RingStatus.ONLINE : RingStatus.OUT_OF_RANGE, grid, signal);
	}

	@Nullable
	public static IGrid grid(Player player, GlobalPos target) {
		return player.level instanceof ServerLevel level ? grid(level.getServer(), target) : null;
	}

	@Nullable
	static IGrid grid(MinecraftServer server, GlobalPos target) {
		ServerLevel linked = server.getLevel(target.dimension());
		if (linked == null || !linked.isLoaded(target.pos())
				|| !(linked.getBlockEntity(target.pos()) instanceof IActionHost terminal)) {
			return null;
		}
		IGridNode node = terminal.getActionableNode();
		return node == null ? null : node.getGrid();
	}

	private static boolean inRange(Player player, IWirelessAccessPoint accessPoint) {
		var location = accessPoint.getLocation();
		if (location.getLevel() != player.level || !accessPoint.isActive()) {
			return false;
		}
		double range = accessPoint.getRange();
		return range > 0 && player.distanceToSqr(Vec3.atCenterOf(location.getPos())) < range * range;
	}

	public boolean online() {
		return status == RingStatus.ONLINE;
	}
}
