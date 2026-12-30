package com.fiw.synapse.neoforge.client.emitter;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.emitter.EmitterContent;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import appeng.client.InitScreens;

/** Client only: the Analog Level Emitter screen, styled by a file under assets/ae2/screens. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class EmitterScreens {
	@SubscribeEvent
	static void screens(RegisterEvent event) {
		event.register(ClientRegistries.MENU_SCREEN, helper -> InitScreens.register(
				(menuType, constructor) -> helper.register(BuiltInRegistries.MENU.getKey(menuType), constructor),
				EmitterContent.menu.get(), AnalogLevelEmitterScreen::new,
				"/screens/applied_synapse/analog_level_emitter.json"));
	}

	private EmitterScreens() {
	}
}
