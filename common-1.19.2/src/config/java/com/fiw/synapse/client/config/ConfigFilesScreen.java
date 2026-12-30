package com.fiw.synapse.client.config;

import com.fiw.synapse.client.compat.Tooltips;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.fiw.synapse.AppliedSynapse;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;

/** The Config button of the mod list: the mod's config files. Forge 1.20.1 has the button but no page for it. */
public final class ConfigFilesScreen extends ConfigListScreen {
	public ConfigFilesScreen(@Nullable Screen parent) {
		super(parent, text("title"));
	}

	@Override
	List<ConfigList.Row> rows() {
		List<ConfigList.Row> rows = new ArrayList<>();
		for (ModConfig.Type type : List.of(ModConfig.Type.CLIENT, ModConfig.Type.SERVER)) {
			String name = type.name().toLowerCase(Locale.ROOT);
			for (ModConfig file : ConfigTracker.INSTANCE.configSets().get(type)) {
				if (file.getModId().equals(AppliedSynapse.MOD_ID)) {
					rows.add(ConfigList.Row.heading(text(name + ".options")));
					rows.add(ConfigList.Row.wide(button(name, file)));
				}
			}
		}
		return rows;
	}

	private Button button(String name, ModConfig file) {
		var spec = (ForgeConfigSpec) file.getSpec();
		Component locked = locked(file.getType(), spec);
		Button button = ConfigButtons.of(text("open", text(name + ".settings")),
				pressed -> minecraft.setScreen(new ConfigFileScreen(this, text(name + ".title"), spec)));
		button.active = locked == null;
		Tooltips.set(button, Tooltip.create(locked != null ? locked : text("file", file.getFileName())));
		return button;
	}

	/** Why the file cannot be changed now, or null. The server's settings belong to who runs the server. */
	@Nullable
	private static Component locked(ModConfig.Type type, ForgeConfigSpec spec) {
		var minecraft = Minecraft.getInstance();
		if (type == ModConfig.Type.SERVER) {
			var server = minecraft.getSingleplayerServer();
			if (server == null && minecraft.level != null) {
				return text("not_online");
			}
			if (server != null && server.isPublished()) {
				return text("not_lan");
			}
			if (server == null) {
				return text("not_loaded");
			}
		}
		return spec.isLoaded() ? null : text("not_loaded");
	}
}
