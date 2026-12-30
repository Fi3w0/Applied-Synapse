package com.fiw.synapse.neoforge.client.ring;

import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.HeldRingArm;
import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.ring.RingSlotFrame;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.neoforge.ring.RingRegistration;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingMenu;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Client wiring of the ring: keys, screen, inventory slot and hand model. */
public final class RingClientRegistration {
	public static void register(IEventBus modBus, ModContainer container) {
		HudConfig.register(container);
		HudRegistration.register(modBus);
		RingRegistration.clientStatus = RingView::receive;
		RingRegistration.clientAim = RingView::receive;
		RingRegistration.clientMap = NetworkMapView::receive;
		modBus.addListener(RegisterKeyMappingsEvent.class, event -> {
			event.registerCategory(RingKeys.CATEGORY);
			for (KeyMapping key : RingKeys.ALL) {
				// The same key in another mod's screen, like JourneyMap's map, is no conflict.
				key.setKeyConflictContext(KeyConflictContext.IN_GAME);
				event.register(key);
			}
		});
		modBus.addListener(RegisterEvent.class, event -> event.register(ClientRegistries.MENU_SCREEN,
				helper -> helper.register(BuiltInRegistries.MENU.getKey(RingContent.menu.get()),
						(MenuScreens.ScreenConstructor<RingMenu, RingScreen>) RingScreen::new)));
		modBus.addListener(RegisterRenderStateModifiersEvent.class,
				event -> event.registerAvatarEntityModifier(new RingHandLayer.Modifier()));
		modBus.addListener(EntityRenderersEvent.AddLayers.class, event -> {
			for (var skin : event.getSkins()) {
				AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(skin);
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
				HeldRingArm.submit(event.getPoseStack(), event.getSubmitNodeCollector(), event.getPackedLight(),
						event.getHand() == InteractionHand.MAIN_HAND ? main : main.getOpposite(),
						event.getSwingProgress(), event.getEquipProgress());
			}
		});
		bus.addListener(ScreenEvent.Render.Background.class,
				event -> RingSlotFrame.draw(event.getScreen(), event.getGuiGraphics(),
						event.getGuiGraphics().mouseX(), event.getGuiGraphics().mouseY()));
		bus.addListener(ScreenEvent.Render.Post.class, event -> RingSlotFrame.tooltip(event.getScreen(),
				event.getGuiGraphics(), event.getGuiGraphics().mouseX(), event.getGuiGraphics().mouseY()));
	}

	private RingClientRegistration() {
	}
}
