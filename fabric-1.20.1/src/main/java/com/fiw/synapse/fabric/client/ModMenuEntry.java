package com.fiw.synapse.fabric.client;

import com.fiw.synapse.client.config.ConfigFilesScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** The settings button in Mod Menu's list, which finds this class through fabric.mod.json. */
public final class ModMenuEntry implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return ConfigFilesScreen::new;
	}
}
