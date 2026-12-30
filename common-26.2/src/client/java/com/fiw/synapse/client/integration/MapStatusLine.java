package com.fiw.synapse.client.integration;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** The line about the ring's network under a map mod's minimap: an intruder, problems, or how it is doing. */
public final class MapStatusLine {
	private static final String KEY = "integration.applied_synapse.minimap_";

	private MapStatusLine() {
	}

	/** Null without a worn ring that shows the HUD, or without its network. */
	@Nullable
	public static Component current() {
		RingStatusPayload status = RingView.status();
		RingStatusPayload.NetworkView network = status.network();
		if (!status.worn() || !status.active(RingCard.HUD) || network == null) {
			return null;
		}
		NetworkMapPayload map = NetworkMapView.current();
		if (map.active() && map.intrusion() != null) {
			return Component.translatable(KEY + "intruder", map.intrusion().intruderName())
					.withStyle(ChatFormatting.RED);
		}
		String energy = network.maxEnergy() <= 0 ? "0%"
				: Math.round(network.energy() * 100 / network.maxEnergy()) + "%";
		return map.active() && map.problemCount() > 0
				? problems(energy, map.problemCount())
				: Component.translatable(KEY + "status", energy, network.busyCpus(), network.cpus())
						.withStyle(ChatFormatting.AQUA);
	}

	public static Component problems(String energy, int count) {
		return (count == 1 ? Component.translatable(KEY + "one_problem", energy)
				: Component.translatable(KEY + "problems", energy, count)).withStyle(ChatFormatting.RED);
	}
}
