package com.fiw.synapse.census;

import com.fiw.synapse.grid.NodeOwner;
import java.util.WeakHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fiw.synapse.core.census.CensusReport;
import com.fiw.synapse.core.census.CensusSort;
import com.fiw.synapse.core.census.DeviceLoad;
import com.fiw.synapse.core.census.NetworkEntry;
import com.fiw.synapse.grid.PlayerNames;

import com.google.common.collect.Multiset;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;

import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.stacks.AEItemKey;
import appeng.hooks.ticking.TickHandler;
import appeng.me.Grid;
import appeng.me.InWorldGridNode;
import appeng.me.service.StatisticsService;
import appeng.me.service.TickManagerService;

/**
 * Server-side census over all active AE2 grids. The only class that reads AE2 internals for
 * the census: the grid list, tick manager and statistics service have no
 * public API. {@link CensusCommand} catches a linkage failure here, so an AE2 change only
 * disables the command.
 */
public final class CensusCollector {
	private static final Map<Grid, Integer> NUMBERS = new WeakHashMap<>();
	private static int lastNumber;

	private CensusCollector() {
	}

	/** Snapshots every non-empty AE2 network currently tracked on the server thread. */
	public static CensusReport collect(MinecraftServer server, CensusSort sort, int limit) {
		return CensusReport.build(entries(server), sort, limit, TickManagerService.MONITORING_ENABLED);
	}

	/** One entry per non-empty network, unsorted and unbounded. */
	public static List<NetworkEntry> entries(MinecraftServer server) {
		boolean timingEnabled = TickManagerService.MONITORING_ENABLED;
		List<NetworkEntry> entries = new ArrayList<>();
		for (Grid grid : TickHandler.instance().getGridList()) {
			if (grid.isEmpty()) {
				continue;
			}
			entries.add(snapshot(server, grid, timingEnabled));
		}
		return entries;
	}

	private static NetworkEntry snapshot(MinecraftServer server, Grid grid, boolean timingEnabled) {
		InWorldGridNode anchor = findLocationNode(grid);
		String dimension = anchor != null && anchor.getLevel() != null
				? anchor.getLevel().dimension().location().toString()
				: "unknown";
		BlockPos pos = anchor != null ? anchor.getLocation() : BlockPos.ZERO;
		int chunks = countChunks(grid);
		var storage = grid.getStorageService();
		int itemTypes = storage != null ? storage.getCachedInventory().size() : 0;
		var crafting = grid.getCraftingService();
		var cpus = crafting != null ? crafting.getCpus() : List.<ICraftingCPU>of();
		int busyCpus = 0;
		for (ICraftingCPU cpu : cpus) {
			if (cpu.isBusy()) {
				busyCpus++;
			}
		}
		String owner = resolvePrimaryOwner(server, grid);
		List<DeviceLoad> devices = collectDevices(grid, timingEnabled);
		return NetworkEntry.of(number(grid), owner, dimension,
				pos.getX(), pos.getY(), pos.getZ(),
				grid.size(), chunks, itemTypes, cpus.size(), busyCpus, devices);
	}

	/** AE2 numbers its networks from version 19 on: here they get one when a census first sees them. */
	public static synchronized int number(Grid grid) {
		return NUMBERS.computeIfAbsent(grid, first -> ++lastNumber);
	}

	private static InWorldGridNode findLocationNode(Grid grid) {
		if (grid.getPivot() instanceof InWorldGridNode pivot) {
			return pivot;
		}
		for (IGridNode node : grid.getNodes()) {
			if (node instanceof InWorldGridNode inWorld) {
				return inWorld;
			}
		}
		return null;
	}

	private static int countChunks(Grid grid) {
		StatisticsService stats = grid.getService(StatisticsService.class);
		if (stats == null) {
			return 0;
		}
		int total = 0;
		for (Multiset<ChunkPos> set : stats.getChunks().values()) {
			total += set.elementSet().size();
		}
		return total;
	}

	private static String resolvePrimaryOwner(MinecraftServer server, Grid grid) {
		Map<UUID, Integer> counts = new HashMap<>();
		for (IGridNode node : grid.getNodes()) {
			UUID profileId = NodeOwner.of(node);
			if (profileId != null) {
				counts.merge(profileId, 1, Integer::sum);
			}
		}
		UUID winner = null;
		int best = 0;
		for (var entry : counts.entrySet()) {
			UUID id = entry.getKey();
			int count = entry.getValue();
			if (count > best || (count == best && winner != null && id.compareTo(winner) < 0)) {
				best = count;
				winner = id;
			}
		}
		return winner == null ? NetworkEntry.UNKNOWN_OWNER : PlayerNames.orShortId(server, winner);
	}

	private static List<DeviceLoad> collectDevices(Grid grid, boolean timingEnabled) {
		if (!(grid.getTickManager() instanceof TickManagerService tickManager)) {
			return List.of();
		}
		Map<String, DeviceTotals> totals = new HashMap<>();
		for (IGridNode node : grid.getNodes()) {
			if (node.getService(IGridTickable.class) == null) {
				continue;
			}
			String name = deviceName(node);
			TickManagerService.NodeStatus status = tickManager.getStatus(node);
			long avgNanos = timingEnabled ? Math.max(0L, tickManager.getAverageTime(node)) : 0L;
			DeviceTotals bucket = totals.computeIfAbsent(name, unused -> new DeviceTotals());
			bucket.count++;
			if (status.awake()) {
				bucket.awakeCount++;
				if (status.currentRate() > 0 && (bucket.fastestRate == 0 || status.currentRate() < bucket.fastestRate)) {
					bucket.fastestRate = status.currentRate();
				}
			}
			bucket.avgNanos += avgNanos;
		}
		List<DeviceLoad> list = new ArrayList<>(totals.size());
		for (var entry : totals.entrySet()) {
			DeviceTotals t = entry.getValue();
			list.add(new DeviceLoad(entry.getKey(), t.count, t.awakeCount, t.fastestRate, t.avgNanos));
		}
		return list;
	}

	private static String deviceName(IGridNode node) {
		AEItemKey visual = node.getVisualRepresentation();
		if (visual != null) {
			String display = visual.getDisplayName().getString();
			if (!display.isBlank()) {
				return display;
			}
		}
		Object owner = node.getOwner();
		return owner != null ? owner.getClass().getSimpleName() : "Unknown";
	}

	private static final class DeviceTotals {
		int count;
		int awakeCount;
		int fastestRate;
		long avgNanos;
	}
}
