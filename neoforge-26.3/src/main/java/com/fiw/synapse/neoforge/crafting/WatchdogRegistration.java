package com.fiw.synapse.neoforge.crafting;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.crafting.CraftingWatchdogMenu;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.neoforge.Registers;

import com.mojang.serialization.Codec;

import net.minecraft.network.codec.ByteBufCodecs;

/** Registry entries of the Crafting Watchdog. */
public final class WatchdogRegistration {
	private static final String NAME = "crafting_watchdog";

	public static void register() {
		WatchdogContent.item = Registers.part(NAME, CraftingWatchdogPart.class, ModelledCraftingWatchdogPart::new)::get;
		WatchdogContent.menu = Registers.MENUS.register(NAME, () -> CraftingWatchdogMenu.buildType(AppliedSynapse.id(NAME)));
		WatchdogContent.exportedSeconds = Registers.component("exported_watchdog_seconds", Codec.INT,
				ByteBufCodecs.VAR_INT);
	}

	private WatchdogRegistration() {
	}
}
