package com.fiw.synapse.neoforge.ring;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.core.ring.PylonSettings;
import com.fiw.synapse.neoforge.Registers;
import com.fiw.synapse.pylon.ChargingPylonBlock;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Registry entries and config of the Charging Pylon. */
public final class PylonRegistration {
	public static void register() {
		var machine = Registers.machine("charging_pylon", ChargingPylonBlock::new, ChargingPylonBlockEntity::new);
		PylonContent.block = machine.block();
		PylonContent.blockEntity = machine.entity();
	}

	/** Server config section of the pylon. */
	public static void define(ModConfigSpec.Builder builder, BooleanSupplier loaded) {
		PylonSettings defaults = PylonSettings.DEFAULT;
		builder.push("charging_pylon");
		var range = builder.comment("Blocks from the pylon to a player it charges.")
				.defineInRange("range", defaults.range(), 1, 32);
		var rate = builder.comment("AE per tick for each item it charges, taken from the network.")
				.defineInRange("charge_per_tick", defaults.chargePerTick(), 1.0, 1_000_000.0);
		var idle = builder.comment("AE per tick the pylon uses on the network.")
				.defineInRange("idle_power", defaults.idlePower(), 0.0, 1_000.0);
		builder.pop();
		PylonContent.settings = () -> !loaded.getAsBoolean() ? defaults
				: new PylonSettings(range.get(), rate.get(), idle.get());
	}

	private PylonRegistration() {
	}
}
