package com.fiw.synapse.neoforge;

import com.fiw.synapse.AppliedSynapse;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Gives every section and value a lang key from its place in the file, such as
 * {@code applied_synapse.configuration.ring.battery}. NeoForge's config screen would use the last name
 * alone, and three sections have an {@code energy_per_item}.
 */
public final class ConfigBuilder extends ModConfigSpec.Builder {
	public static final String KEY = AppliedSynapse.MOD_ID + ".configuration.";

	private String section = "";

	@Override
	public ModConfigSpec.Builder push(String path) {
		section = path;
		translation(KEY + path);
		return super.push(path);
	}

	@Override
	public ModConfigSpec.BooleanValue define(String path, boolean defaultValue) {
		named(path);
		return super.define(path, defaultValue);
	}

	@Override
	public ModConfigSpec.IntValue defineInRange(String path, int defaultValue, int min, int max) {
		named(path);
		return super.defineInRange(path, defaultValue, min, max);
	}

	@Override
	public ModConfigSpec.DoubleValue defineInRange(String path, double defaultValue, double min, double max) {
		named(path);
		return super.defineInRange(path, defaultValue, min, max);
	}

	@Override
	public <V extends Enum<V>> ModConfigSpec.EnumValue<V> defineEnum(String path, V defaultValue) {
		named(path);
		return super.defineEnum(path, defaultValue);
	}

	private void named(String path) {
		translation(KEY + section + "." + path);
	}
}
