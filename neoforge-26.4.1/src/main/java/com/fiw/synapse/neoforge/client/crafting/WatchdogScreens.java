package com.fiw.synapse.neoforge.client.crafting;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.crafting.WatchdogContent;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import appeng.client.InitScreens;

/** Client only: the Crafting Watchdog screen, styled by a file under assets/ae2/screens. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class WatchdogScreens {
	@SubscribeEvent
	static void screens(RegisterEvent event) {
		event.register(ClientRegistries.MENU_SCREEN, helper -> InitScreens.register(
				(menuType, constructor) -> helper.register(BuiltInRegistries.MENU.getKey(menuType), constructor),
				WatchdogContent.menu.get(), CraftingWatchdogScreen::new,
				"/screens/applied_synapse/crafting_watchdog.json"));
	}

	private WatchdogScreens() {
	}
}
