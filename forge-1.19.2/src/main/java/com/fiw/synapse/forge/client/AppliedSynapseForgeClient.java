package com.fiw.synapse.forge.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import appeng.api.util.AEColor;
import appeng.client.render.StaticItemColor;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.client.ring.FeedScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.forge.ScannerRegistration;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.compat.ExtraModels;
import com.fiw.synapse.client.integration.adapter.FtbChunksAdapter;
import com.fiw.synapse.client.DeviceMarker;
import com.fiw.synapse.client.AppliedSynapseClient;
import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.client.holo.HoloTerminalRenderer;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.client.scanner.ScannerOutlines;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.client.config.ConfigFilesScreen;
import com.fiw.synapse.client.integration.adapter.XaeroAdapter;
import com.fiw.synapse.forge.client.machine.MachineModels;
import com.fiw.synapse.forge.client.ring.RingClientRegistration;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.card.RegulatorScreen;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.scanner.ScannerOutlinesPayload;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.client.Minecraft;
import net.minecraft.util.FastColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;

import appeng.init.client.InitScreens;

/**
 * Forge client entry point. This class is not loaded on a dedicated server.
 * Registration and event wiring only: no game logic here.
 */
public final class AppliedSynapseForgeClient {
	/** AE2 reads screen styles from its own namespace only. */
	private static final String STYLES = "/screens/applied_synapse/";

	public static void register(IEventBus modEventBus) {
		AppliedSynapseClient.init();
		ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory(ConfigFilesScreen::new));
		ExtraModels.find = id -> Minecraft.getInstance().getModelManager().getModel(id);
		RingClientRegistration.register(modEventBus);
		MachineModels.register(modEventBus);
		modEventBus.addListener(PlaneGeometry::register);
		modEventBus.addListener((RegisterColorHandlersEvent.Item event) -> {
			var fluix = new StaticItemColor(AEColor.TRANSPARENT);
			event.register(fluix,
					TerminalContent.emitterTerminal.get(), CommunityContent.item.get(),
					FarmingContent.plane.get(), BusContent.exportBus.get(), BusContent.importBus.get(),
					BusContent.storageBus.get());
		});
		if (ModList.get().isLoaded("ftbchunks")) {
			FtbChunksAdapter.register();
		}
		if (ModList.get().isLoaded("xaerominimap")) {
			NetworkMapView.markMapModPresent();
			XaeroAdapter.register();
		}
		if (ModList.get().isLoaded("journeymap")) {
			NetworkMapView.markMapModPresent();
		}
		ScannerRegistration.clientOutlines = ScannerOutlines::receive;
		MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
					if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
					// The camera's turn is already set for the shaders at this stage, so the event's pose would add it twice.
					ScannerOutlines.render(new PoseStack());
					DeviceMarker.render(new PoseStack());
				});
		MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
			ScannerOutlines.clear();
			DeviceMarker.clear();
		});
		SpinningItemModel.register(modEventBus);
		modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(HoloContent.blockEntity.get(), HoloTerminalRenderer::new));
		modEventBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
			InitScreens.register(StockContent.menu.get(), StockKeeperScreen::new, STYLES + "stock_keeper.json");
			InitScreens.register(FilterContent.menu.get(), RuleFilterScreen::new, STYLES + "rule_filter.json");
			InitScreens.register(FilterContent.busMenu.get(), RuleFilterScreen::new, STYLES + "rule_filter.json");
			InitScreens.register(CardContent.regulatorMenu.get(), RegulatorScreen::new, STYLES + "regulator.json");
			InitScreens.register(RingContent.feedMenu.get(), FeedScreen::new, STYLES + "auto_feed.json");
			InitScreens.register(RingContent.ringFeedMenu.get(), FeedScreen::new, STYLES + "auto_feed.json");
			InitScreens.register(CardContent.busRegulatorMenu.get(), RegulatorScreen::new, STYLES + "regulator.json");
			InitScreens.register(TerminalContent.emitterMenu.get(), EmitterTerminalScreen::new, STYLES + "emitter_terminal.json");
			InitScreens.register(P2PContent.managerMenu.get(), P2PManagerScreen::new, STYLES + "p2p_manager.json");
			InitScreens.register(CraftingQueueContent.menu.get(), CraftingQueueScreen::new, STYLES + "crafting_queue.json");
			InitScreens.register(BusContent.menu.get(), RuleBusScreen::new, STYLES + "rule_bus.json");
			InitScreens.<HarvestPlaneMenu, HarvestPlaneScreen>register(FarmingContent.menu.get(),
					HarvestPlaneScreen::new, HarvestPlaneScreen.STYLE);
		}));
	}

	private AppliedSynapseForgeClient() {
	}
}
