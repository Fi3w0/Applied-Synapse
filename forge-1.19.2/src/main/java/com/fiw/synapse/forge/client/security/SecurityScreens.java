package com.fiw.synapse.forge.client.security;

import net.minecraft.client.gui.screens.MenuScreens;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunitySettingsScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.security.SecurityContent;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import appeng.init.client.InitScreens;

/** Client only: the Security Station screen and the three Community Terminal screens. */
@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD, modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class SecurityScreens {
	@SubscribeEvent
	static void screens(FMLClientSetupEvent event) {
		event.enqueueWork(() -> {
			MenuScreens.register(SecurityContent.menu.get(), StationScreen::new);
			InitScreens.register(CommunityContent.menu.get(), CommunityTerminalScreen::new,
					"/screens/applied_synapse/community_terminal.json");
			InitScreens.register(CommunityContent.settingsMenu.get(), CommunitySettingsScreen::new,
					"/screens/applied_synapse/community_settings.json");
			InitScreens.register(CommunityContent.logMenu.get(), CommunityLogScreen::new,
					"/screens/applied_synapse/community_log.json");
		});
	}

	private SecurityScreens() {
	}
}
