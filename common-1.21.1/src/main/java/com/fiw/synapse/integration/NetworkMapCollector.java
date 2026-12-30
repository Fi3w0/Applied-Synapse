package com.fiw.synapse.integration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.integration.IntrusionAlert;
import com.fiw.synapse.core.integration.NetworkMapMath;
import com.fiw.synapse.core.integration.NetworkMarker;
import com.fiw.synapse.core.integration.NetworkMarkerKind;
import com.fiw.synapse.crafting.cpu.CraftingCpus;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridParts;
import com.fiw.synapse.scanner.Problem;
import com.fiw.synapse.scanner.ProblemCollector;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.ids.AEComponents;
import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;

/**
 * Collects network map markers, problem count and base intrusion alerts on the server only.
 * Sent to trusted ring wearers so minimap adapters and the ME HUD never compute network state
 * on the client.
 */
public final class NetworkMapCollector {
	private static final Map<IGrid, Map<ResourceKey<Level>, Survey>> SURVEYS = new WeakHashMap<>();
	private static int lastScannedNodes;

	/**
	 * What is the same for all wearers on a network who are in one dimension.
	 *
	 * @param markers null while the map is switched off
	 */
	private record Survey(long time, int intrusionRange,
			@Nullable List<NetworkMarker> markers, @Nullable IntrusionAlert intrusion) {
	}

	private NetworkMapCollector() {
	}

	/** Grid nodes inspected during the last {@link #collect} call (for tests and diagnostics). */
	public static int lastScannedNodes() {
		return lastScannedNodes;
	}

	/** Collects markers, problems and intrusion alerts for an online ring wearer. */
	public static NetworkMapPayload collect(Player player, IGrid grid, ItemStack ring) {
		return collect(player, grid, ring, true, 0);
	}

	/**
	 * Collects markers, problems and intrusion alerts for an online ring wearer, skipping device,
	 * CPU and problem scans whenever the caller does not need them.
	 *
	 * @param maxAge how many ticks old the devices and the alert may be; 0 looks at the network now
	 */
	public static NetworkMapPayload collect(Player player, IGrid grid, ItemStack ring, boolean needProblemCount,
			int maxAge) {
		if (!(player.level() instanceof ServerLevel level)) {
			return NetworkMapPayload.EMPTY;
		}
		ResourceKey<Level> dimension = level.dimension();
		boolean mapEnabled = FeatureToggleManager.isEnabled(FeatureId.NETWORK_MAP);
		Survey survey = survey(level, grid, mapEnabled, maxAge);
		List<NetworkMarker> raw = mapEnabled ? new ArrayList<>(survey.markers()) : null;

		int problemCount = 0;
		GlobalPos target = ring.get(AEComponents.WIRELESS_LINK_TARGET);
		if ((mapEnabled || needProblemCount) && target != null && level.getServer() != null) {
			GridLink link = new GridLink(target.dimension(), target.pos());
			ProblemCollector.Scan scan = ProblemCollector.scanCached(level.getServer(), link, grid,
					ScannerContent.settings.get());
			List<Problem> problems = ProblemCollector.notable(grid, scan);
			problemCount = problems.size();
			if (mapEnabled) {
				for (Problem problem : problems) {
					if (problem.dimension().equals(dimension)) {
						var box = problem.box();
						int mx = (box.minX() + box.maxX()) / 2;
						int my = (box.minY() + box.maxY()) / 2;
						int mz = (box.minZ() + box.maxZ()) / 2;
						raw.add(new NetworkMarker(mx, my, mz, NetworkMarkerKind.PROBLEM,
								label(problem.device())));
					}
				}
			}
		}

		List<NetworkMarker> markers = !mapEnabled ? List.of()
				: NetworkMapMath.dedupeAndCap(raw, player.blockPosition().getX(),
						player.blockPosition().getZ(), NetworkMapMath.MAX_MARKERS);
		return new NetworkMapPayload(true, dimension, markers, survey.intrusion(), problemCount);
	}

	/** With a stranger in the dimension this goes through every node, so wearers share the answer for a moment. */
	private static Survey survey(ServerLevel level, IGrid grid, boolean mapEnabled, int maxAge) {
		ResourceKey<Level> dimension = level.dimension();
		long now = level.getGameTime();
		int range = intrusionRange();
		Map<ResourceKey<Level>, Survey> surveys = SURVEYS.computeIfAbsent(grid, unused -> new HashMap<>());
		Survey last = surveys.get(dimension);
		lastScannedNodes = 0;
		if (last != null && last.intrusionRange() == range
				&& (last.markers() != null) == mapEnabled && now >= last.time() && now - last.time() < maxAge) {
			return last;
		}
		List<NetworkMapMath.Candidate> untrusted = untrustedCandidates(level.players(), grid, range);
		List<NetworkMarker> markers = mapEnabled ? new ArrayList<>() : null;
		List<NetworkMapMath.Pos3> nodePoints = untrusted.isEmpty() ? null : new ArrayList<>();
		if (mapEnabled || nodePoints != null) {
			collectDevices(grid, dimension, markers, nodePoints);
		}
		if (mapEnabled) {
			collectCpus(grid, dimension, markers);
		}
		Survey survey = new Survey(now, range, markers, nodePoints == null ? null
				: NetworkMapMath.nearestIntruder(untrusted, nodePoints, range));
		surveys.put(dimension, survey);
		return survey;
	}

	/** The configured alert range, or 0 while an admin has the alert switched off. */
	private static int intrusionRange() {
		return FeatureToggleManager.isEnabled(FeatureId.INTRUSION_ALERT)
				? SecurityContent.settings.get().intrusionRange() : 0;
	}

	private static void collectDevices(IGrid grid, ResourceKey<Level> dimension,
			@Nullable List<NetworkMarker> out, @Nullable List<NetworkMapMath.Pos3> nodePoints) {
		Consumer<IGridNode> look = node -> {
			lastScannedNodes++;
			recordDeviceMarker(node, dimension, out, nodePoints);
		};
		if (nodePoints == null) {
			GridParts.each(grid, type -> IChestOrDrive.class.isAssignableFrom(type)
					|| type == SecurityStationBlockEntity.class, look);
		} else {
			grid.getNodes().forEach(look);
		}
	}

	private static void recordDeviceMarker(IGridNode node, ResourceKey<Level> dimension,
			@Nullable List<NetworkMarker> out, @Nullable List<NetworkMapMath.Pos3> nodePoints) {
		if (node.getLevel() == null || !node.getLevel().dimension().equals(dimension)) {
			return;
		}
		BlockPos pos = GridParts.position(node);
		if (pos == null) {
			return;
		}
		if (nodePoints != null) {
			nodePoints.add(new NetworkMapMath.Pos3(pos.getX(), pos.getY(), pos.getZ()));
		}
		if (out == null) {
			return;
		}
		Object owner = node.getOwner();
		if (owner instanceof SecurityStationBlockEntity station && station.trust() != null) {
			out.add(new NetworkMarker(pos.getX(), pos.getY(), pos.getZ(), NetworkMarkerKind.SECURITY_STATION,
					label(station.getDisplayName())));
		} else if (owner instanceof IChestOrDrive && owner instanceof BlockEntity be) {
			String label = label(be.getBlockState().getBlock().getName());
			out.add(new NetworkMarker(pos.getX(), pos.getY(), pos.getZ(), NetworkMarkerKind.DRIVE, label));
		}
	}

	/** The lang key of a plain name, so each player reads it in their language; else the text itself. */
	private static String label(Component name) {
		String text = name.getContents() instanceof TranslatableContents key && key.getArgs().length == 0
				&& name.getSiblings().isEmpty() ? key.getKey() : name.getString();
		return text.substring(0, Math.min(NetworkMapPayload.MAX_LABEL, text.length()));
	}

	private static void collectCpus(IGrid grid, ResourceKey<Level> dimension, List<NetworkMarker> out) {
		Set<Object> marked = new HashSet<>();
		for (ICraftingCPU cpu : grid.getCraftingService().getCpus()) {
			var place = CraftingCpus.place(cpu);
			if (place == null || !place.level().dimension().equals(dimension)
					|| !marked.add(CraftingCpus.computer(cpu))) {
				continue;
			}
			BlockPos min = place.min();
			BlockPos max = place.max();
			String label = cpu.getName() != null ? label(cpu.getName()) : "gui.applied_synapse.crafting_cpu";
			out.add(new NetworkMarker((min.getX() + max.getX()) / 2, (min.getY() + max.getY()) / 2,
					(min.getZ() + max.getZ()) / 2, NetworkMarkerKind.CRAFTING_CPU, label));
		}
	}

	/** Checks untrusted players in {@code level} near any node of a guarded network. */
	@Nullable
	public static IntrusionAlert detectIntrusion(ServerLevel level, IGrid grid,
			List<NetworkMapMath.Pos3> nodePoints) {
		return detectIntrusion(level.players(), grid, nodePoints);
	}

	/** Public for game tests: evaluates intrusion against an explicit player list. */
	@Nullable
	public static IntrusionAlert detectIntrusion(List<? extends ServerPlayer> players, IGrid grid,
			List<NetworkMapMath.Pos3> nodePoints) {
		int range = intrusionRange();
		if (range <= 0 || nodePoints.isEmpty()) {
			return null;
		}
		List<NetworkMapMath.Candidate> untrusted = untrustedCandidates(players, grid, range);
		return untrusted.isEmpty() ? null : NetworkMapMath.nearestIntruder(untrusted, nodePoints, range);
	}

	private static List<NetworkMapMath.Candidate> untrustedCandidates(List<? extends ServerPlayer> players,
			IGrid grid, int range) {
		if (range <= 0 || players.isEmpty()) {
			return List.of();
		}
		NetworkGuard guard = NetworkGuard.of(grid);
		SecurityStationBlockEntity station = guard == null ? null : guard.station();
		if (station == null) {
			return List.of();
		}
		List<NetworkMapMath.Candidate> untrusted = null;
		for (ServerPlayer other : players) {
			// Not whether they may use the network: lockdown shuts out trusted players too.
			if (other.isSpectator() || station.trust().isTrusted(other.getUUID()) || GuardRules.isAdmin(other)) {
				continue;
			}
			if (untrusted == null) {
				untrusted = new ArrayList<>();
			}
			untrusted.add(new NetworkMapMath.Candidate(other.getGameProfile().getName(),
					other.getX(), other.getY(), other.getZ()));
		}
		return untrusted == null ? List.of() : untrusted;
	}
}
