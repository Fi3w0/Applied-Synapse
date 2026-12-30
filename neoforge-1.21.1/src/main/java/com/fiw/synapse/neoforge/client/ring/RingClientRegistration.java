package com.fiw.synapse.neoforge.client.ring;

import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.integration.WorldBeacons;
import com.fiw.synapse.client.ring.HeldRingArm;
import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.ring.RingSlotFrame;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.neoforge.ring.RingRegistration;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

/** Client wiring of the ring: keys, screen, inventory slot and hand model. */
public final class RingClientRegistration {
	public static void register(IEventBus modBus, ModContainer container) {
		HudConfig.register(container);
		HudRegistration.register(modBus);
		RingRegistration.clientStatus = RingView::receive;
		RingRegistration.clientAim = RingView::receive;
		RingRegistration.clientMap = NetworkMapView::receive;
		modBus.addListener(RegisterKeyMappingsEvent.class, event -> {
			for (KeyMapping key : RingKeys.ALL) {
				// The same key in another mod's screen, like JourneyMap's map, is no conflict.
				key.setKeyConflictContext(KeyConflictContext.IN_GAME);
				event.register(key);
			}
		});
		modBus.addListener(RegisterMenuScreensEvent.class,
				event -> event.register(RingContent.menu.get(), RingScreen::new));
		modBus.addListener(ModelEvent.RegisterGeometryLoaders.class, RingGeometry::register);
		modBus.addListener(ModelEvent.RegisterAdditional.class, RingHandLayer::register);
		modBus.addListener(EntityRenderersEvent.AddLayers.class, event -> {
			for (var skin : event.getSkins()) {
				PlayerRenderer renderer = event.getSkin(skin);
				if (renderer != null) {
					renderer.addLayer(new RingHandLayer(renderer));
				}
			}
		});
		var bus = NeoForge.EVENT_BUS;
		bus.addListener(ClientTickEvent.Post.class, event -> RingKeys.tick(Minecraft.getInstance()));
		bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
			RingView.clear();
			RingHud.clear();
		});
		bus.addListener(RenderHandEvent.class, event -> {
			if (MeRingItem.isRing(event.getItemStack())) {
				var main = Minecraft.getInstance().player.getMainArm();
				HeldRingArm.submit(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(),
						event.getHand() == InteractionHand.MAIN_HAND ? main : main.getOpposite(),
						event.getSwingProgress(), event.getEquipProgress());
			}
		});
		bus.addListener(RenderLevelStageEvent.class, event -> {
			if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
				WorldBeacons.render(event.getPoseStack());
			}
		});
		bus.addListener(ContainerScreenEvent.Render.Background.class,
				event -> RingSlotFrame.draw(event.getContainerScreen(), event.getGuiGraphics(),
						event.getMouseX(), event.getMouseY()));
		bus.addListener(ScreenEvent.Render.Post.class, event -> RingSlotFrame.tooltip(event.getScreen(),
				event.getGuiGraphics(), event.getMouseX(), event.getMouseY()));
	}

	private RingClientRegistration() {
	}
}
