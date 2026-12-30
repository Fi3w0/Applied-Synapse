package com.fiw.synapse.neoforge.client.security;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunitySettingsScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.StationMenu;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import appeng.client.InitScreens;

/** Client only: the Security Station screen and the three Community Terminal screens. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class SecurityScreens {
	@SubscribeEvent
	static void screens(RegisterEvent event) {
		event.register(ClientRegistries.MENU_SCREEN, helper -> {
			InitScreens.ScreenRegistrar screens = (menuType, constructor) -> helper
					.register(BuiltInRegistries.MENU.getKey(menuType), constructor);
			helper.register(BuiltInRegistries.MENU.getKey(SecurityContent.menu.get()),
					(MenuScreens.ScreenConstructor<StationMenu, StationScreen>) StationScreen::new);
			InitScreens.register(screens, CommunityContent.menu.get(), CommunityTerminalScreen::new,
					"/screens/applied_synapse/community_terminal.json");
			InitScreens.register(screens, CommunityContent.settingsMenu.get(), CommunitySettingsScreen::new,
					"/screens/applied_synapse/community_settings.json");
			InitScreens.register(screens, CommunityContent.logMenu.get(), CommunityLogScreen::new,
					"/screens/applied_synapse/community_log.json");
		});
	}

	private SecurityScreens() {
	}
}
