package com.fiw.synapse.security;

import appeng.api.exceptions.FailedConnectionException;
import com.fiw.synapse.AppliedSynapse;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.mixin.QuantumClusterAccessor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.util.AEColor;
import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.me.GridConnection;
import appeng.me.InWorldGridNode;
import appeng.parts.AEBasePart;

/**
 * Gives back the links {@link NetworkGuardService} cut, once nothing is against them any more: the owner
 * trusts the player, or the station is gone. AE2 looks for neighbours only when a device is placed or
 * loaded, so without this a friend's cable would stay cut until its chunk loads again. A link comes back
 * only when the networks at both of its ends accept the device at the other.
 */
final class LinkRestorer {
	private LinkRestorer() {
	}

	/** Every device on a network now, to restore the links of after a change that may split it. */
	static List<IGridNode> devices(@Nullable IGridNode device) {
		List<IGridNode> devices = new ArrayList<>();
		if (device != null) {
			device.getGrid().getNodes().forEach(devices::add);
		}
		return devices;
	}

	static void restore(List<IGridNode> devices) {
		for (IGridNode device : devices) {
			// Devices that went in the meantime have no guard to ask.
			if (GuardRules.guardOf(device) == null) {
				continue;
			}
			if (device instanceof InWorldGridNode placed) {
				toNeighbours(placed);
			}
			if (device.getOwner() instanceof AEBasePart part && part.getHost() != null) {
				onItsCable(part);
			}
			for (RemoteLink link : remoteLinks(device)) {
				if (mayLink(device, link.other())) {
					link.reconnect().run();
				}
			}
		}
	}

	private static void toNeighbours(InWorldGridNode device) {
		ServerLevel level = device.getLevel();
		for (Direction side : Direction.values()) {
			BlockPos beside = device.getLocation().relative(side);
			if (!device.isExposedOnSide(side) || !level.isLoaded(beside)) {
				continue;
			}
			IGridNode other = GridHelper.getExposedNode(level, beside, side.getOpposite());
			if (other != null && colorsMatch(device.getGridColor(), other.getGridColor()) && mayLink(device, other)) {
				link(device, other, side);
			}
		}
	}

	/** A cable and the parts on it are linked inside their block. */
	private static void onItsCable(AEBasePart part) {
		IPartHost host = part.getHost();
		IPart cable = host.getPart((Direction) null);
		if (cable == null) {
			return;
		}
		for (Direction side : Direction.values()) {
			IPart other = host.getPart(side);
			if (other != null && (part == cable || part == other) && mayLink(cable.getGridNode(), other.getGridNode())) {
				link(cable.getGridNode(), other.getGridNode(), null);
			}
		}
	}

	/** {@code side} is the direction from the first to the second, or null for two devices in one block. */
	private static void link(IGridNode device, IGridNode other, @Nullable Direction side) {
		try {
			GridConnection.create(device, other, side);
		} catch (FailedConnectionException refused) {
			AppliedSynapse.LOGGER.debug("AE2 did not link {} and {}", device, other, refused);
		}
	}

	private static List<RemoteLink> remoteLinks(IGridNode device) {
		List<RemoteLink> links = new ArrayList<>();
		if (device.getOwner() instanceof QuantumBridgeBlockEntity bridge && bridge.getCluster() != null
				&& bridge.getCluster().getCenter() == bridge) {
			var believed = ((QuantumClusterAccessor) bridge.getCluster()).applied_synapse$connection();
			IGridConnection link = believed == null ? null : believed.getConnection();
			if (link != null) {
				links.add(new RemoteLink(link.a() == device ? link.b() : link.a(), () -> {
					believed.setConnection(null);
					bridge.getCluster().updateStatus(true);
				}));
			}
		}
		for (var others : SecurityContent.REMOTE_LINKS) {
			links.addAll(others.apply(device));
		}
		return links;
	}

	private static boolean mayLink(@Nullable IGridNode a, @Nullable IGridNode b) {
		if (a == null || b == null || a == b) {
			return false;
		}
		NetworkGuard guardA = GuardRules.guardOf(a);
		NetworkGuard guardB = GuardRules.guardOf(b);
		if (guardA == null || guardB == null || !guardA.accepts(b) || !guardB.accepts(a)) {
			return false;
		}
		for (IGridConnection link : a.getConnections()) {
			if (link.getOtherSide(a) == b) {
				return false;
			}
		}
		return true;
	}

	private static boolean colorsMatch(AEColor a, AEColor b) {
		return a == b || a == AEColor.TRANSPARENT || b == AEColor.TRANSPARENT;
	}
}
