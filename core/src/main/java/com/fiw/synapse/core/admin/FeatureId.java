package com.fiw.synapse.core.admin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Every toggleable item, block, part and feature of Applied Synapse. Item and block toggles use
 * the exact registry path under {@code applied_synapse:}, so lookup from a registry key is 1:1.
 */
public enum FeatureId {
	ME_STOCK_KEEPER("me_stock_keeper"),
	ME_SECURITY_STATION("me_security_station"),
	HOLO_TERMINAL("holo_terminal"),
	CHARGING_PYLON("charging_pylon"),
	ME_CRAFTING_QUEUE("me_crafting_queue"),
	FI3W0_PLUSH("fi3w0_plush"),
	PUFFERFISH_PLUSH("pufferfish_plush"),
	ME_RULE_IMPORT_BUS("me_rule_import_bus"),
	ME_RULE_EXPORT_BUS("me_rule_export_bus"),
	ME_RULE_STORAGE_BUS("me_rule_storage_bus"),
	HARVESTING_PLANE("harvesting_plane"),
	ANALOG_LEVEL_EMITTER("analog_level_emitter"),
	CRAFTING_WATCHDOG("crafting_watchdog"),
	EMITTER_TERMINAL("emitter_terminal"),
	COMMUNITY_TERMINAL("community_terminal"),
	RULE_FILTER("rule_filter"),
	REGULATOR_CARD("regulator_card"),
	P2P_MANAGER_CARD("p2p_manager_card"),
	RANGE_CARD("range_card"),
	CROP_HARVESTER_MODULE("crop_harvester_module"),
	TREE_FELLER_MODULE("tree_feller_module"),
	REPLANT_MODULE("replant_module"),
	ME_RING("me_ring"),
	AUTO_FEED_CARD("auto_feed_card"),
	HUD_CARD("hud_card"),
	ARROW_SUPPLY_CARD("arrow_supply_card"),
	TOTEM_BACKUP_CARD("totem_backup_card"),
	ROCKET_SUPPLY_CARD("rocket_supply_card"),
	QUICK_DEPOSIT_CARD("quick_deposit_card"),
	RECHARGE_CARD("recharge_card"),
	OVERFLOW_CARD("overflow_card"),
	LOADOUT_CARD("loadout_card"),
	LAMPLIGHTER_CARD("lamplighter_card"),
	DENSE_ENERGY_CARD("dense_energy_card"),
	SINGULARITY_ENERGY_CARD("singularity_energy_card"),
	CREATIVE_ENERGY_CARD("creative_energy_card"),
	SIGNAL_CARD("signal_card"),
	ANCHOR_CHECKER("anchor_checker"),
	SYNAPSE_WRENCH("synapse_wrench"),
	NETWORK_SCANNER("network_scanner"),
	ENCRYPTED_CELL("encrypted_cell"),
	PRIORITY_BOUNDS("priority_bounds"),
	RING_LOCKDOWN("ring_lockdown"),
	CENSUS_COMMAND("census_command"),
	WAYPOINTS("waypoints"),
	TEAM_MARKS("team_marks"),
	NETWORK_MAP("network_map"),
	INTRUSION_ALERT("intrusion_alert"),
	ACCESS_LOG("access_log"),
	BROKEN_PATTERN_CHECK("broken_pattern_check");

	private static final Map<String, FeatureId> BY_ID;

	static {
		Map<String, FeatureId> map = new LinkedHashMap<>();
		for (FeatureId value : values()) {
			map.put(value.id, value);
		}
		BY_ID = Collections.unmodifiableMap(map);
	}

	private final String id;

	FeatureId(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public static boolean isKnown(String id) {
		return id != null && BY_ID.containsKey(id);
	}

	public static Set<String> allIds() {
		return BY_ID.keySet();
	}
}
