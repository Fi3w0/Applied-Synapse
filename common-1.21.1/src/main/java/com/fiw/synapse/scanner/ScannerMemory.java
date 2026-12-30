package com.fiw.synapse.scanner;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.grid.GridLink;

import appeng.api.networking.IGrid;

/**
 * Server-side records of the networks scanners are linked to, by link. Kept in memory only and
 * capped: the least recently scanned network is dropped first. Also caches the most recent scan
 * per {@link IGrid} so staggered ring wearers on the same network share one pass per interval.
 * The loader clears it when the server stops.
 */
public final class ScannerMemory {
	private static final int MAX_NETWORKS = 256;
	private static final Map<GridLink, NetworkRecord> RECORDS = new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<GridLink, NetworkRecord> eldest) {
			return size() > MAX_NETWORKS;
		}
	};
	private static final Map<IGrid, GridScan> GRID_SCANS = new WeakHashMap<>();

	record GridScan(long tick, ProblemCollector.Scan scan) {
	}

	private ScannerMemory() {
	}

	static synchronized NetworkRecord of(GridLink link) {
		return RECORDS.computeIfAbsent(link, l -> new NetworkRecord());
	}

	@Nullable
	static synchronized ProblemCollector.Scan recentScan(IGrid grid, long gameTime, int maxAgeTicks) {
		GridScan cached = GRID_SCANS.get(grid);
		if (cached != null && gameTime >= cached.tick() && gameTime - cached.tick() < maxAgeTicks) {
			return cached.scan();
		}
		return null;
	}

	static synchronized void rememberScan(IGrid grid, long gameTime, ProblemCollector.Scan scan) {
		GRID_SCANS.put(grid, new GridScan(gameTime, scan));
	}

	public static synchronized void clear() {
		RECORDS.clear();
		GRID_SCANS.clear();
		ProblemCollector.clearCounts();
	}
}
