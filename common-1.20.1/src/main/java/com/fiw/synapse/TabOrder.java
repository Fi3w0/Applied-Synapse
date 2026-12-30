package com.fiw.synapse;

import java.util.List;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;

/** The order of the mod's creative tab: every item, sorted by what it is for. */
public final class TabOrder {
	public static final ResourceKey<CreativeModeTab> KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
			AppliedSynapse.id("main"));
	/** Blocks, cable parts, what goes into the parts, the cell, hand tools, the ring with its cards, decoration. */
	private static final List<String> ORDER = List.of(
			"me_stock_keeper", "me_crafting_queue", "me_security_station", "holo_terminal", "charging_pylon",
			"community_terminal", "emitter_terminal", "crafting_watchdog", "analog_level_emitter",
			"me_rule_import_bus", "me_rule_export_bus", "me_rule_storage_bus", "harvesting_plane",
			"rule_filter", "regulator_card", "p2p_manager_card",
			"crop_harvester_module", "tree_feller_module", "replant_module", "range_card",
			"encrypted_cell",
			"synapse_wrench", "network_scanner", "anchor_checker",
			"me_ring", "dense_energy_card", "singularity_energy_card", "creative_energy_card", "signal_card",
			"hud_card", "quick_deposit_card", "loadout_card", "overflow_card", "recharge_card",
			"auto_feed_card", "arrow_supply_card", "rocket_supply_card", "totem_backup_card", "lamplighter_card",
			"fi3w0_plush", "pufferfish_plush");

	/** Where an item stands in the tab. One nobody gave a place comes last. */
	public static int place(ResourceLocation id) {
		int place = ORDER.indexOf(id.getPath());
		return place < 0 ? ORDER.size() : place;
	}

	/** How many places the tab has. */
	public static int places() {
		return ORDER.size();
	}

	private TabOrder() {
	}
}
