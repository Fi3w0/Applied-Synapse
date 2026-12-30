package com.fiw.synapse.forge.client.emitter;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.emitter.EmitterContent;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import appeng.init.client.InitScreens;

/** Client only: the Analog Level Emitter screen, styled by a file under assets/ae2/screens. */
@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD, modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class EmitterScreens {
	@SubscribeEvent
	static void screens(FMLClientSetupEvent event) {
		event.enqueueWork(() -> {
			InitScreens.register(EmitterContent.menu.get(), AnalogLevelEmitterScreen::new,
					"/screens/applied_synapse/analog_level_emitter.json");
		});
	}

	private EmitterScreens() {
	}
}
