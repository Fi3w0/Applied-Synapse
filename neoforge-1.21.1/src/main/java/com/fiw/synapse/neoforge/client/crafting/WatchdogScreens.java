package com.fiw.synapse.neoforge.client.crafting;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.crafting.WatchdogContent;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import appeng.init.client.InitScreens;

/** Client only: the Crafting Watchdog screen, styled by a file under assets/ae2/screens. */
@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD, modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class WatchdogScreens {
	@SubscribeEvent
	static void screens(RegisterMenuScreensEvent event) {
		InitScreens.register(event, WatchdogContent.menu.get(), CraftingWatchdogScreen::new,
				"/screens/applied_synapse/crafting_watchdog.json");
	}

	private WatchdogScreens() {
	}
}
