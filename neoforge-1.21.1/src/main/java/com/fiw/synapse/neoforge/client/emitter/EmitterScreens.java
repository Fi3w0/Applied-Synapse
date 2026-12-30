package com.fiw.synapse.neoforge.client.emitter;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.emitter.EmitterContent;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import appeng.init.client.InitScreens;

/** Client only: the Analog Level Emitter screen, styled by a file under assets/ae2/screens. */
@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD, modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class EmitterScreens {
	@SubscribeEvent
	static void screens(RegisterMenuScreensEvent event) {
		InitScreens.register(event, EmitterContent.menu.get(), AnalogLevelEmitterScreen::new,
				"/screens/applied_synapse/analog_level_emitter.json");
	}

	private EmitterScreens() {
	}
}
