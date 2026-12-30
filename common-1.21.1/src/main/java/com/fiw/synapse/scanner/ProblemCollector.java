package com.fiw.synapse.scanner;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import java.util.WeakHashMap;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.grid.GridLink;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.helpers.patternprovider.PatternProviderLogicHost;

/**
 * Works out the problems of one network, on the server only: devices without a
 * channel, pattern providers that cannot push or wait, broken patterns, stuck
 * buses, stuck crafting jobs and devices whose chunk unloaded. Two scanners on the same network
 * in the same tick share one scan.
 */
public final class ProblemCollector {
	/** The result of one scan; {@code powered} is false when the network has no power. */
	public record Scan(boolean powered, List<Problem> problems) {
	}

	/** Parts on one cable with nothing different to say about them are one problem. */
	private record Key(ResourceKey<Level> dimension, ProblemBox box, Component detail) {
	}

	private static final Map<IGrid, Long> FULL_SCANS = new WeakHashMap<>();

	private ProblemCollector() {
	}

	/** Number of full network problem scans executed for {@code grid} (for tests and diagnostics). */
	public static long fullScanCount(IGrid grid) {
		return FULL_SCANS.getOrDefault(grid, 0L);
	}

	static void clearCounts() {
		FULL_SCANS.clear();
	}

	/**
	 * Reuses a recent scan of {@code grid} within {@code settings.scanTicks()} when available,
	 * so staggered background ring updates on one network share a single full scan per interval.
	 */
	public static Scan scanCached(MinecraftServer server, GridLink link, IGrid grid, ScannerSettings settings) {
		long gameTime = server.overworld().getGameTime();
		Scan recent = ScannerMemory.recentScan(grid, gameTime, settings.scanTicks());
		if (recent != null) {
			return recent;
		}
		return scan(server, link, grid, settings);
	}

	/**
	 * What the ring's HUD and the map tell about a scan. While jobs wait in a Crafting Queue every CPU has
	 * work lined up, so one standing still is no news. The scanner itself still lists it.
	 */
	public static List<Problem> notable(IGrid grid, Scan scan) {
		if (scan.problems().stream().noneMatch(ProblemCollector::isStuckJob) || !hasQueuedJobs(grid)) {
			return scan.problems();
		}
		return scan.problems().stream().filter(problem -> !isStuckJob(problem)).toList();
	}

	private static boolean isStuckJob(Problem problem) {
		return problem.box().kind() == ProblemKind.CRAFTING_STUCK;
	}

	private static boolean hasQueuedJobs(IGrid grid) {
		for (var queue : grid.getActiveMachines(CraftingQueueBlockEntity.class)) {
			if (!queue.queue().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether a recent scan of {@code grid} found a problem covering {@code pos} in {@code dimension}.
	 * Reads only the cached scan and never starts a new one.
	 */
	public static boolean hasProblemAt(MinecraftServer server, IGrid grid, ResourceKey<Level> dimension, BlockPos pos) {
		long gameTime = server.overworld().getGameTime();
		int maxAge = Math.max(40, ScannerContent.settings.get().scanTicks() * 2);
		Scan recent = ScannerMemory.recentScan(grid, gameTime, maxAge);
		if (recent == null || recent.problems().isEmpty()) {
			return false;
		}
		return notable(grid, recent).stream().anyMatch(problem -> problem.dimension().equals(dimension)
				&& problem.box().contains(pos.getX(), pos.getY(), pos.getZ()));
	}

	public static Scan scan(MinecraftServer server, GridLink link, IGrid grid, ScannerSettings settings) {
		NetworkRecord record = ScannerMemory.of(link);
		long gameTime = server.overworld().getGameTime();
		if (record.lastScan != null && record.lastScanTick == gameTime) {
			return record.lastScan;
		}
		FULL_SCANS.merge(grid, 1L, Long::sum);
		long elapsed = record.elapsed(gameTime, settings.scanTicks());
		long stuck = settings.stuckTicks();
		boolean powered = grid.getEnergyService().isNetworkPowered();
		Map<Key, Problem> found = new LinkedHashMap<>();
		List<Problem> list = new ArrayList<>();
		NodePlaces places = record.places;
		places.start();
		ProviderChecks providers = new ProviderChecks(record);
		BusChecks buses = new BusChecks(record, grid);

		for (IGridNode node : grid.getNodes()) {
			GlobalPos pos = places.of(node);
			if (pos == null) {
				continue;
			}
			Object owner = node.getOwner();
			if (powered && node.hasGridBooted() && node.hasFlag(GridFlags.REQUIRE_CHANNEL)
					&& !node.meetsChannelRequirements()) {
				list.add(new Problem(pos.dimension(), Devices.box(ProblemKind.NO_CHANNEL, pos), Devices.name(node),
						Component.empty()));
			}
			ProviderState provider = node.getLevel() == null ? null : provider(owner);
			if (provider != null) {
				providers.check(Devices.Device.of(pos, owner), Devices.name(node), provider, node.getLevel(), list);
			} else if (owner instanceof PatternContainer container && node.getLevel() != null) {
				providers.checkPatterns(Devices.Device.of(pos, owner), Devices.name(node),
						container.getTerminalPatternInventory(), node.getLevel(), list);
			}
			buses.check(pos, node, owner);
		}
		providers.finish(elapsed, stuck, list);
		buses.finish(elapsed, stuck, list);
		CraftingChecks.check(grid, record, elapsed, stuck, list);
		boolean moved = places.finish();
		Predicate<GlobalPos> loaded = pos -> isLoaded(server, pos);
		Set<GlobalPos> unloaded = moved || !record.devices.remembersAll()
				? record.devices.update(places.all(), loaded, settings.memoryLimit())
				: record.devices.updateUnchanged(loaded);
		for (GlobalPos pos : unloaded) {
			list.add(new Problem(pos.dimension(), Devices.box(ProblemKind.UNLOADED, pos),
					Component.translatable("scanner.applied_synapse.unloaded_device"), Component.empty()));
		}
		for (Problem problem : list) {
			found.putIfAbsent(new Key(problem.dimension(), problem.box(), problem.detail()), problem);
		}
		record.lastScan = new Scan(powered, List.copyOf(found.values()));
		ScannerMemory.rememberScan(grid, gameTime, record.lastScan);
		return record.lastScan;
	}

	@Nullable
	private static ProviderState provider(Object owner) {
		if (owner instanceof PatternProviderLogicHost host) {
			return ProviderState.of(host.getLogic());
		}
		for (var other : ScannerContent.OTHER_PROVIDERS) {
			ProviderState state = other.apply(owner);
			if (state != null) {
				return state;
			}
		}
		return null;
	}

	private static boolean isLoaded(MinecraftServer server, GlobalPos pos) {
		ServerLevel level = server.getLevel(pos.dimension());
		return level != null && level.isLoaded(pos.pos());
	}
}
