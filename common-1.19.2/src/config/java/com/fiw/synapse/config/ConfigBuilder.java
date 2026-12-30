package com.fiw.synapse.config;

import com.fiw.synapse.AppliedSynapse;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Gives every section and value a lang key from its place in the file, such as
 * {@code applied_synapse.configuration.ring.battery}. Forge's config screen would use the last name
 * alone, and three sections have an {@code energy_per_item}.
 */
public final class ConfigBuilder extends ForgeConfigSpec.Builder {
	public static final String KEY = AppliedSynapse.MOD_ID + ".configuration.";

	private String section = "";

	@Override
	public ForgeConfigSpec.Builder push(String path) {
		section = path;
		translation(KEY + path);
		return super.push(path);
	}

	@Override
	public ForgeConfigSpec.BooleanValue define(String path, boolean defaultValue) {
		named(path);
		return super.define(path, defaultValue);
	}

	@Override
	public ForgeConfigSpec.IntValue defineInRange(String path, int defaultValue, int min, int max) {
		named(path);
		return super.defineInRange(path, defaultValue, min, max);
	}

	@Override
	public ForgeConfigSpec.DoubleValue defineInRange(String path, double defaultValue, double min, double max) {
		named(path);
		return super.defineInRange(path, defaultValue, min, max);
	}

	@Override
	public <V extends Enum<V>> ForgeConfigSpec.EnumValue<V> defineEnum(String path, V defaultValue) {
		named(path);
		return super.defineEnum(path, defaultValue);
	}

	private void named(String path) {
		translation(KEY + section + "." + path);
	}
}
