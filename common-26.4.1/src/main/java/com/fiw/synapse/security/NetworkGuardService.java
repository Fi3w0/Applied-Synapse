package com.fiw.synapse.security;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.security.NodeAudit;
import com.fiw.synapse.encrypted.CellBinder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridServiceProvider;
import appeng.hooks.ticking.TickHandler;
import appeng.parts.AEBasePart;

/**
 * Guards one network. Tracks the Security Stations on it and, whenever devices join, cuts the
 * links between the network's members and devices placed by players the owner does not trust.
 * Cutting only removes the connection; no block or part is broken or dropped.
 * <p>
 * A device is a member when it was on the network when the guarding station was placed, when a
 * trusted player placed it, or when no player placed it. The admission is saved with the device
 * (AE2's per-node service data), so a reload does not turn old devices into strangers.
 */
public final class NetworkGuardService implements NetworkGuard, IGridServiceProvider {
	private static final String MARK = "applied_synapse:admitted";
	private static final Comparator<SecurityStationBlockEntity> FIRST_PLACED = Comparator
			.comparingLong(SecurityStationBlockEntity::placedAt)
			.thenComparing(SecurityStationBlockEntity::key);

	private final IGrid grid;
	private final Set<IGridNode> stations = new LinkedHashSet<>();
	private final Set<IGridNode> drives = new LinkedHashSet<>();
	private final Map<IGridNode, UUID> marks = new HashMap<>();
	private boolean dirty;
	private boolean cellsDirty;
	private int auditedToggles = -1;
	@Nullable
	private SecurityStationBlockEntity lastBoundStation;
	private long lastCellGeneration = -1;
	private long cellBindScans;

	public NetworkGuardService(IGrid grid) {
		this.grid = grid;
	}

	/** Marks drives on this network as needing encrypted-cell binding on the next tick. */
	public void markCellsDirty() {
		cellsDirty = true;
	}

	/** Number of drive/chest scans performed on this network (for tests and diagnostics). */
	public long cellBindScans() {
		return cellBindScans;
	}

	@Override
	@Nullable
	public SecurityStationBlockEntity station() {
		if (stations.isEmpty() || !FeatureToggleManager.isEnabled(FeatureId.ME_SECURITY_STATION)) {
			return null;
		}
		SecurityStationBlockEntity first = null;
		for (IGridNode node : stations) {
			if (node.getOwner() instanceof SecurityStationBlockEntity station && !station.isRemoved()
					&& station.trust() != null && (first == null || FIRST_PLACED.compare(station, first) < 0)) {
				first = station;
			}
		}
		return first;
	}

	@Override
	public void addNode(IGridNode node, @Nullable CompoundTag savedData) {
		Object owner = node.getOwner();
		if (owner instanceof SecurityStationBlockEntity) {
			stations.add(node);
			NetworkDoor.watch(grid.getStorageService().getInventory(), this);
			cellsDirty = true;
		}
		if (owner instanceof IChestOrDrive) {
			drives.add(node);
			cellsDirty = true;
		}
		if (savedData != null) {
			savedData.read(MARK, UUIDUtil.CODEC).ifPresent(key -> marks.put(node, key));
		}
		dirty = true;
	}

	@Override
	public void removeNode(IGridNode node) {
		if (stations.remove(node)) {
			cellsDirty = true;
			dirty = true;
		}
		drives.remove(node);
		marks.remove(node);
	}

	@Override
	public void saveNodeData(IGridNode node, CompoundTag savedData) {
		UUID key = marks.get(node);
		if (key != null) {
			savedData.store(MARK, UUIDUtil.CODEC, key);
		}
	}

	// Both ends of the tick: devices can join while packets are handled or while levels tick, and
	// the audit must run before AE2 gives a joined device its first tick.
	@Override
	public void onServerStartTick() {
		auditIfDirty();
	}

	@Override
	public void onServerEndTick() {
		auditIfDirty();
		SecurityStationBlockEntity station = station();
		if (station == null) {
			if (lastBoundStation != null) {
				lastBoundStation = null;
				if (!drives.isEmpty()) {
					CellBinder.refreshDrives(drives);
				}
			}
			return;
		}
		long gen = CellBinder.generation();
		if (cellsDirty || station != lastBoundStation || gen != lastCellGeneration) {
			cellsDirty = false;
			lastBoundStation = station;
			lastCellGeneration = gen;
			if (!drives.isEmpty()) {
				cellBindScans += CellBinder.bindDrives(drives, station);
			}
		}
	}

	private void auditIfDirty() {
		// Devices can join while the station is switched off; they are checked when it is on again.
		int toggles = FeatureToggleManager.version();
		if (dirty || toggles != auditedToggles) {
			if (auditedToggles != -1 && toggles != auditedToggles && !stations.isEmpty() && station() == null) {
				// Switched off by an admin. Not now: links merge networks, and AE2 is going through them.
				List<IGridNode> devices = LinkRestorer.devices(stations.iterator().next());
				TickHandler.instance().addCallable(null, () -> LinkRestorer.restore(devices));
			}
			auditedToggles = toggles;
			dirty = false;
			audit();
		}
	}

	/** Runs the audit now. Public for game tests; the service runs it on its own. */
	public void audit() {
		SecurityStationBlockEntity station = station();
		if (station == null) {
			return;
		}
		UUID key = station.key();
		List<IGridNode> nodes = new ArrayList<>();
		grid.getNodes().forEach(nodes::add);
		if (station.takeAdmission()) {
			nodes.forEach(node -> mark(node, key));
		}
		NodeAudit<IGridNode> audit = new NodeAudit<>(station.trust());
		List<NodeAudit.Link<IGridNode>> cuts = audit.cuts(nodes, node -> facts(node, key), NetworkGuardService::linked);
		for (IGridNode node : nodes) {
			if (audit.isMember(facts(node, key))) {
				mark(node, key);
			}
		}
		Set<UUID> told = new HashSet<>();
		for (NodeAudit.Link<IGridNode> link : cuts) {
			for (IGridConnection connection : link.stranger().getConnections()) {
				if (connection.getOtherSide(link.stranger()) == link.member()) {
					connection.destroy();
				}
			}
			UUID placer = link.stranger().getOwningPlayerProfileId();
			if (placer != null && told.add(placer)) {
				tell(link.stranger(), placer, station);
			}
		}
		if (!cuts.isEmpty()) {
			AppliedSynapse.LOGGER.info("Security Station at {} cut {} link(s) to devices of untrusted players",
					station.getBlockPos(), cuts.size());
		}
	}

	@Override
	public boolean accepts(IGridNode device) {
		SecurityStationBlockEntity station = station();
		return station == null || new NodeAudit<IGridNode>(station.trust()).isMember(facts(device, station.key()));
	}

	private NodeAudit.Facts facts(IGridNode node, UUID key) {
		return new NodeAudit.Facts(node.getOwningPlayerProfileId(), key.equals(marks.get(node)));
	}

	private static List<IGridNode> linked(IGridNode node) {
		List<IGridNode> out = new ArrayList<>();
		for (IGridConnection connection : node.getConnections()) {
			out.add(connection.getOtherSide(node));
		}
		return out;
	}

	private void mark(IGridNode node, UUID key) {
		if (key.equals(marks.put(node, key))) {
			return;
		}
		// The mark is saved with the device's own data, so its block or part must be saved again.
		if (node.getOwner() instanceof BlockEntity blockEntity) {
			blockEntity.setChanged();
		} else if (node.getOwner() instanceof AEBasePart part && part.getHost() != null) {
			part.getHost().markForSave();
		}
	}

	private static void tell(IGridNode node, UUID placer, SecurityStationBlockEntity station) {
		ServerPlayer player = node.getLevel().getServer().getPlayerList().getPlayer(placer);
		if (player != null) {
			player.sendSystemMessage(Component.translatable("message.applied_synapse.security.cut",
					station.trust().ownerName()));
		}
	}
}
