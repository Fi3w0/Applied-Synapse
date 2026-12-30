package com.fiw.synapse.neoforge.ring;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.ring.RingContent;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config section of the ME Ring and its cards. */
public final class RingConfig {
	/**
	 * The ring item reads its battery size on the client too, where a server config is only
	 * loaded inside a world. Until then the defaults apply.
	 */
	public static void define(ModConfigSpec.Builder builder, BooleanSupplier loaded) {
		RingSettings defaults = RingSettings.DEFAULT;
		builder.push("ring");
		var battery = builder.comment("AE the ring holds with no energy cards.")
				.defineInRange("battery", defaults.battery(), 1_000.0, 100_000_000.0);
		var dense = builder.comment("Battery multiples each Dense Energy Card adds. AE2's Energy Card adds 1.")
				.defineInRange("dense_energy_card_multiplier", defaults.densePerCard(), 1, 99);
		var singularity = builder.comment("Battery multiples a Singularity Energy Card adds.")
				.defineInRange("singularity_energy_card_multiplier", defaults.singularityPerCard(), 1, 99);
		var idle = builder.comment("AE per tick each active function card uses while the ring is online.")
				.defineInRange("idle_energy_per_card", defaults.idlePerCard(), 0.0, 1_000.0);
		var perItem = builder.comment("AE from the ring for each item a card moves to or from the network.")
				.defineInRange("energy_per_item", defaults.energyPerItem(), 0.0, 10_000.0);
		var totem = builder.comment("AE from the ring for one Totem backup.")
				.defineInRange("totem_energy", defaults.totemEnergy(), 0.0, 1_000_000.0);
		var cooldown = builder.comment("Ticks before the Totem backup card works again.")
				.defineInRange("totem_cooldown", defaults.totemCooldown(), 0, 72_000);
		var feed = builder.comment("In the mode Auto eat, Auto-feed eats when the food level is at or below this (20 is full).")
				.defineInRange("auto_feed_below", defaults.feedBelow(), 0, 19);
		var rockets = builder.comment("Rocket supply tops the offhand up to this many rockets.")
				.defineInRange("rockets_kept", defaults.rocketsKept(), 1, 64);
		var recharge = builder.comment("AE per tick the Recharge card moves from the network into the ring, and as much into the terminal inside.")
				.defineInRange("recharge_per_tick", defaults.rechargePerTick(), 0.0, 100_000.0);
		var signal = builder.comment("AE per tick the ring uses while only the Signal Card keeps it online.")
				.defineInRange("signal_card_energy", defaults.signalPerTick(), 0.0, 10_000.0);
		var marks = builder.comment("Ticks a team mark stays visible.")
				.defineInRange("team_mark_lifetime", defaults.markLifetime(), 20, 72_000);
		builder.pop();
		RingContent.settings = () -> !loaded.getAsBoolean() ? defaults : new RingSettings(battery.get(), dense.get(),
				singularity.get(), idle.get(), perItem.get(), totem.get(), cooldown.get(), feed.get(), rockets.get(), recharge.get(),
				signal.get(), marks.get());
	}

	private RingConfig() {
	}
}
