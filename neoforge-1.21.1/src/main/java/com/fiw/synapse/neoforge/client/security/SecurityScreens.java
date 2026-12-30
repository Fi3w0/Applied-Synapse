package com.fiw.synapse.neoforge.client.security;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunitySettingsScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.security.SecurityContent;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import appeng.init.client.InitScreens;

/** Client only: the Security Station screen and the three Community Terminal screens. */
@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD, modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class SecurityScreens {
	@SubscribeEvent
	static void screens(RegisterMenuScreensEvent event) {
		event.register(SecurityContent.menu.get(), StationScreen::new);
		InitScreens.register(event, CommunityContent.menu.get(), CommunityTerminalScreen::new,
				"/screens/applied_synapse/community_terminal.json");
		InitScreens.register(event, CommunityContent.settingsMenu.get(), CommunitySettingsScreen::new,
				"/screens/applied_synapse/community_settings.json");
		InitScreens.register(event, CommunityContent.logMenu.get(), CommunityLogScreen::new,
				"/screens/applied_synapse/community_log.json");
	}

	private SecurityScreens() {
	}
}
