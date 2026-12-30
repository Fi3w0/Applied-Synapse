package com.fiw.synapse.p2p;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.p2p.P2PFrequency;
import com.fiw.synapse.grid.GridEnergy;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;
import com.fiw.synapse.grid.GridParts;
import com.fiw.synapse.grid.PartTarget;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.me.service.P2PService;
import appeng.parts.p2p.MEP2PTunnelPart;
import appeng.parts.p2p.P2PTunnelPart;

/** Server-side lookup and editing of P2P tunnels across all dimensions of a bound ME network. */
public final class P2PCollector {
	private static final double ACTION_ENERGY_COST = 10.0;

	private P2PCollector() {
	}

	/** Resolves a card's bound network across dimensions, returning null when unloaded or offline. */
	@Nullable
	public static BoundGrid resolveBound(MinecraftServer server, @Nullable GridLink binding) {
		if (binding == null) {
			return null;
		}
		ServerLevel level = server.getLevel(binding.dimension());
		if (level == null) {
			return null;
		}
		IGrid grid = GridLookup.find(level, binding.pos());
		if (grid == null || !grid.getEnergyService().isNetworkPowered()) {
			return null;
		}
		return new BoundGrid(level, grid);
	}

	/** Collects every P2P tunnel hosted on {@code grid} across all loaded dimensions. */
	public static List<P2PEntry> collect(IGrid grid) {
		List<P2PTunnelPart<?>> tunnels = new ArrayList<>();
		Map<Short, Integer> outputCounts = new HashMap<>();
		Map<Short, P2PTunnelPart<?>> inputByFreq = new HashMap<>();

		GridParts.each(grid, P2PTunnelPart.class::isAssignableFrom, node -> {
			var tunnel = (P2PTunnelPart<?>) node.getOwner();
			if (tunnel instanceof MEP2PTunnelPart && !node.hasFlag(GridFlags.REQUIRE_CHANNEL)
					|| !PartTarget.isPlaced(tunnel)) {
				return;
			}
			tunnels.add(tunnel);
			short freq = tunnel.getFrequency();
			if (freq != P2PFrequency.UNBOUND) {
				if (tunnel.isOutput()) {
					outputCounts.merge(freq, 1, Integer::sum);
				} else {
					inputByFreq.put(freq, tunnel);
				}
			}
		});

		List<P2PEntry> entries = new ArrayList<>(tunnels.size());
		for (P2PTunnelPart<?> tunnel : tunnels) {
			short freq = tunnel.getFrequency();
			P2PTunnelPart<?> input = freq == P2PFrequency.UNBOUND ? null : inputByFreq.get(freq);
			boolean hasMatchingInput = input != null && tunnel.getClass().isInstance(input);
			int linked = !tunnel.isOutput() && freq != P2PFrequency.UNBOUND
					? outputCounts.getOrDefault(freq, 0)
					: 0;
			entries.add(new P2PEntry(PartTarget.of(tunnel), tunnel.getPartItem().asItem(), PartTarget.customName(tunnel),
					freq, tunnel.isOutput(), linked, hasMatchingInput, PartTarget.isActive(tunnel)));
		}
		return P2PEntry.sorted(entries);
	}

	/** Renames a P2P tunnel on {@code grid}. Empty string clears the custom name. */
	public static boolean rename(IGrid grid, MinecraftServer server, PartTarget target, String rawName) {
		P2PTunnelPart<?> tunnel = target.find(grid, server, P2PTunnelPart.class);
		if (tunnel == null || !consumeEnergy(grid)) {
			return false;
		}
		PartTarget.rename(tunnel, rawName);
		return true;
	}

	/** Assigns a tunnel as an output on {@code freq}, or unbinds it when {@code freq == 0}. */
	public static boolean setOutputFrequency(IGrid grid, MinecraftServer server, PartTarget target, short freq) {
		P2PTunnelPart<?> tunnel = target.find(grid, server, P2PTunnelPart.class);
		if (tunnel == null || !tunnel.isOutput() && !P2PInternals.available() || !consumeEnergy(grid)) {
			return false;
		}
		if (!tunnel.isOutput() && !P2PInternals.setOutput(tunnel, true)) {
			return false;
		}
		P2PService.get(grid).updateFreq(tunnel, freq);
		tunnel.onTunnelConfigChange();
		return true;
	}

	/**
	 * Makes {@code (dimension, pos, side)} the Input for {@code requestedFreq} (or a newly generated
	 * frequency when {@code requestedFreq == 0}). Any previous Input on that frequency is unbound to
	 * prevent loops while all existing outputs on that frequency stay linked to the new Input.
	 * An Input of another tunnel type keeps its frequency: its outputs cannot link to this one.
	 */
	public static boolean moveInput(IGrid grid, MinecraftServer server, PartTarget target, short requestedFreq) {
		P2PTunnelPart<?> tunnel = target.find(grid, server, P2PTunnelPart.class);
		if (tunnel == null || !P2PInternals.available()) {
			return false;
		}
		P2PService p2p = P2PService.get(grid);
		if (requestedFreq != P2PFrequency.UNBOUND) {
			P2PTunnelPart<?> holder = p2p.getInput(requestedFreq);
			if (holder != null && holder.getClass() != tunnel.getClass()) {
				return false;
			}
		}
		if (!consumeEnergy(grid)) {
			return false;
		}
		short freq = requestedFreq == P2PFrequency.UNBOUND ? p2p.newFrequency() : requestedFreq;
		P2PTunnelPart<?> previousInput = p2p.getInput(freq);
		if (previousInput != null && previousInput != tunnel) {
			P2PInternals.setOutput(previousInput, true);
			p2p.updateFreq(previousInput, P2PFrequency.UNBOUND);
			previousInput.onTunnelConfigChange();
		}
		if (!P2PInternals.setOutput(tunnel, false)) {
			return false;
		}
		p2p.updateFreq(tunnel, freq);
		tunnel.onTunnelConfigChange();
		return true;
	}

	/** Unbinds a tunnel (clears frequency to 0 and marks as output). */
	public static boolean unbind(IGrid grid, MinecraftServer server, PartTarget target) {
		return setOutputFrequency(grid, server, target, P2PFrequency.UNBOUND);
	}

	private static boolean consumeEnergy(IGrid grid) {
		var energy = grid.getEnergyService();
		return energy.isNetworkPowered() && GridEnergy.pay(energy, ACTION_ENERGY_COST);
	}

	public record BoundGrid(ServerLevel level, IGrid grid) {
	}
}
