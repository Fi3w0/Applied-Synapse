package com.fiw.synapse.client.config;

import java.util.List;

import com.electronwill.nightconfig.core.UnmodifiableConfig;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import net.minecraftforge.common.ForgeConfigSpec;

/** The sections of one config file. */
final class ConfigFileScreen extends ConfigListScreen {
	private final ForgeConfigSpec spec;

	ConfigFileScreen(Screen parent, Component title, ForgeConfigSpec spec) {
		super(parent, title);
		this.spec = spec;
	}

	@Override
	List<ConfigList.Row> rows() {
		return spec.getValues().valueMap().entrySet().stream().map(section -> {
			Component name = Component.translatable(spec.getLevelTranslationKey(List.of(section.getKey())));
			return ConfigList.Row.named(text("open", name), null, Button.builder(text("open", text("edit")),
					pressed -> minecraft.setScreen(new ConfigValuesScreen(this, under(title, name), spec,
							(UnmodifiableConfig) section.getValue()))).build());
		}).toList();
	}
}
