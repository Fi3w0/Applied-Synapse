package com.fiw.synapse.forge.client.crafting;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.crafting.WatchdogContent;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import appeng.init.client.InitScreens;

/** Client only: the Crafting Watchdog screen, styled by a file under assets/ae2/screens. */
@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD, modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class WatchdogScreens {
	@SubscribeEvent
	static void screens(FMLClientSetupEvent event) {
		event.enqueueWork(() -> {
			InitScreens.register(WatchdogContent.menu.get(), CraftingWatchdogScreen::new,
					"/screens/applied_synapse/crafting_watchdog.json");
		});
	}

	private WatchdogScreens() {
	}
}
