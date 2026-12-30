package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.SavedTags;
import com.fiw.synapse.security.NetworkGuard;

import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;

/**
 * The ring's link to its network. Like AE2's wireless terminal: linked in a Wireless Access
 * Point, and working only within range of an active access point of that network, in the
 * same dimension, unless an add-on lets AE2's terminals reach further ({@link TerminalReach}) or
 * the ring has a Signal Card.
 *
 * @param bySignal online only thanks to the Signal Card, which costs energy
 */
public record RingLink(RingStatus status, @Nullable IGrid grid, boolean bySignal) {
	private RingLink(RingStatus status, @Nullable IGrid grid) {
		this(status, grid, false);
	}

	private static final RingLink UNLINKED = new RingLink(RingStatus.UNLINKED, null);
	private static final RingLink NO_NETWORK = new RingLink(RingStatus.NO_NETWORK, null);

	/** Reads the linked Wireless Access Point position written by AE2's WirelessTerminalItem.LINKABLE_HANDLER. */
	@Nullable
	public static GlobalPos target(ItemStack ring) {
		CompoundTag tag = ring.getTag();
		if (tag == null || !tag.contains("accessPoint", Tag.TAG_COMPOUND)) {
			return null;
		}
		return SavedTags.read(tag, "accessPoint", GlobalPos.CODEC).orElse(null);
	}

	public static RingLink check(Player player, ItemStack ring) {
		GlobalPos target = target(ring);
		if (target == null) {
			return UNLINKED;
		}
		IGrid grid = grid(player, target);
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
		return player.level() instanceof ServerLevel level ? grid(level.getServer(), target) : null;
	}

	@Nullable
	static IGrid grid(MinecraftServer server, GlobalPos target) {
		ServerLevel linked = server.getLevel(target.dimension());
		if (linked == null || !linked.isLoaded(target.pos())
				|| !(linked.getBlockEntity(target.pos()) instanceof IWirelessAccessPoint accessPoint)) {
			return null;
		}
		return accessPoint.getGrid();
	}

	private static boolean inRange(Player player, IWirelessAccessPoint accessPoint) {
		var location = accessPoint.getLocation();
		if (location.getLevel() != player.level() || !accessPoint.isActive()) {
			return false;
		}
		double range = accessPoint.getRange();
		return range > 0 && player.distanceToSqr(location.getPos().getCenter()) < range * range;
	}

	public boolean online() {
		return status == RingStatus.ONLINE;
	}
}
