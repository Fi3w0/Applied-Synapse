package com.fiw.synapse.forge.client.ring;

import com.fiw.synapse.client.compat.LastInput;
import com.fiw.synapse.client.compat.Tooltips;
import com.fiw.synapse.client.compat.GuiGraphics;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.ContainerScreenEvent;
import com.fiw.synapse.client.config.HudConfig;
import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.integration.WorldBeacons;
import com.fiw.synapse.client.ring.HeldRingArm;
import com.fiw.synapse.client.ring.RingHandLayer;
import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.ring.RingSlotFrame;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.forge.ring.RingRegistration;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;

/** Client wiring of the ring: keys, screen, inventory slot and hand model. */
public final class RingClientRegistration {
	public static void register(IEventBus modBus) {
		ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, HudConfig.define());
		HudRegistration.register(modBus);
		RingRegistration.clientStatus = RingView::receive;
		RingRegistration.clientAim = RingView::receive;
		RingRegistration.clientMap = NetworkMapView::receive;
		modBus.addListener((RegisterKeyMappingsEvent event) -> {
			for (KeyMapping key : RingKeys.ALL) {
				// The same key in another mod's screen, like JourneyMap's map, is no conflict.
				key.setKeyConflictContext(KeyConflictContext.IN_GAME);
				event.register(key);
			}
		});
		modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(
				() -> MenuScreens.register(RingContent.menu.get(), RingScreen::new)));
		modBus.addListener(RingGeometry::register);
		modBus.addListener((ModelEvent.RegisterAdditional event) -> {
			event.register(RingHandLayer.PLAIN);
			event.register(RingHandLayer.LIT);
		});
		modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
			for (var skin : event.getSkins()) {
				PlayerRenderer renderer = event.getSkin(skin);
				if (renderer != null) {
					renderer.addLayer(new RingHandLayer(renderer));
				}
			}
		});
		var bus = MinecraftForge.EVENT_BUS;
		bus.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) {
				RingKeys.tick(Minecraft.getInstance());
			}
		});
		bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
			RingView.clear();
			RingHud.clear();
		});
		bus.addListener((RenderHandEvent event) -> {
			if (MeRingItem.isRing(event.getItemStack())) {
				var main = Minecraft.getInstance().player.getMainArm();
				HeldRingArm.submit(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(),
						event.getHand() == InteractionHand.MAIN_HAND ? main : main.getOpposite(),
						event.getSwingProgress(), event.getEquipProgress());
			}
		});
		bus.addListener((RenderLevelStageEvent event) -> {
			if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
				// The camera's turn is already set for the shaders at this stage.
				WorldBeacons.render(new PoseStack());
			}
		});
		bus.addListener((ContainerScreenEvent.Render.Background event) -> RingSlotFrame.draw(event.getContainerScreen(),
						new GuiGraphics(event.getPoseStack()),
						event.getMouseX(), event.getMouseY()));
		bus.addListener((ScreenEvent.Render.Post event) -> {
			RingSlotFrame.tooltip(event.getScreen(), new GuiGraphics(event.getPoseStack()), event.getMouseX(),
					event.getMouseY());
			Tooltips.render(event.getScreen(), event.getPoseStack(), event.getMouseX(), event.getMouseY());
		});
		bus.addListener((ScreenEvent.KeyPressed.Pre event) -> LastInput.keyboard(true));
		bus.addListener((ScreenEvent.MouseButtonPressed.Pre event) -> LastInput.keyboard(false));
	}

	private RingClientRegistration() {
	}
}
