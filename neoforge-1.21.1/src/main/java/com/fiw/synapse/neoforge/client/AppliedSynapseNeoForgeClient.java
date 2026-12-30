package com.fiw.synapse.neoforge.client;

import appeng.api.util.AEColor;
import appeng.client.render.StaticItemColor;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.neoforge.ScannerRegistration;
import com.fiw.synapse.AppliedSynapse;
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
import com.fiw.synapse.neoforge.client.integration.FtbChunksAdapter;
import com.fiw.synapse.neoforge.client.integration.XaeroAdapter;
import com.fiw.synapse.neoforge.client.machine.MachineModels;
import com.fiw.synapse.neoforge.client.ring.RingClientRegistration;
import com.fiw.synapse.client.ring.FeedScreen;
import com.fiw.synapse.ring.RingContent;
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

import net.minecraft.util.FastColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

import appeng.init.client.InitScreens;

/**
 * NeoForge client entry point. This class is not loaded on a dedicated server.
 * Registration and event wiring only: no game logic here.
 */
@Mod(value = AppliedSynapse.MOD_ID, dist = Dist.CLIENT)
public final class AppliedSynapseNeoForgeClient {
	/** AE2 reads screen styles from its own namespace only. */
	private static final String STYLES = "/screens/applied_synapse/";

	public AppliedSynapseNeoForgeClient(IEventBus modEventBus, ModContainer modContainer) {
		AppliedSynapseClient.init();
		RingClientRegistration.register(modEventBus, modContainer);
		// The Config button of the mod list, as AE2 has it.
		modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
		MachineModels.register(modEventBus);
		modEventBus.addListener(ModelEvent.RegisterGeometryLoaders.class, PlaneGeometry::register);
		modEventBus.addListener(RegisterColorHandlersEvent.Item.class, event -> {
			var fluix = new StaticItemColor(AEColor.TRANSPARENT);
			event.register((stack, tint) -> FastColor.ARGB32.opaque(fluix.getColor(stack, tint)),
					TerminalContent.emitterTerminal.get(), CommunityContent.item.get(),
					FarmingContent.plane.get(), BusContent.exportBus.get(), BusContent.importBus.get(),
					BusContent.storageBus.get());
		});
		if (ModList.get().isLoaded("ftbchunks")) {
			NetworkMapView.markMapModPresent();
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
		NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, event -> {
					if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
					ScannerOutlines.render(event.getPoseStack());
					DeviceMarker.render(event.getPoseStack());
				});
		NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
			ScannerOutlines.clear();
			DeviceMarker.clear();
		});
		SpinningItemModel.register(modEventBus);
		modEventBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
				event -> event.registerBlockEntityRenderer(HoloContent.blockEntity.get(), HoloTerminalRenderer::new));
		modEventBus.addListener(RegisterRenderBuffersEvent.class,
				event -> event.registerRenderBuffer(HoloTerminalRenderer.beamRenderType()));
		modEventBus.addListener(RegisterMenuScreensEvent.class, event -> {
			InitScreens.register(event, StockContent.menu.get(), StockKeeperScreen::new, STYLES + "stock_keeper.json");
			InitScreens.register(event, FilterContent.menu.get(), RuleFilterScreen::new, STYLES + "rule_filter.json");
			InitScreens.register(event, FilterContent.busMenu.get(), RuleFilterScreen::new, STYLES + "rule_filter.json");
			InitScreens.register(event, CardContent.regulatorMenu.get(), RegulatorScreen::new, STYLES + "regulator.json");
			InitScreens.register(event, RingContent.feedMenu.get(), FeedScreen::new, STYLES + "auto_feed.json");
			InitScreens.register(event, RingContent.ringFeedMenu.get(), FeedScreen::new, STYLES + "auto_feed.json");
			InitScreens.register(event, CardContent.busRegulatorMenu.get(), RegulatorScreen::new, STYLES + "regulator.json");
			InitScreens.register(event, TerminalContent.emitterMenu.get(), EmitterTerminalScreen::new, STYLES + "emitter_terminal.json");
			InitScreens.register(event, P2PContent.managerMenu.get(), P2PManagerScreen::new, STYLES + "p2p_manager.json");
			InitScreens.register(event, CraftingQueueContent.menu.get(), CraftingQueueScreen::new, STYLES + "crafting_queue.json");
			InitScreens.register(event, BusContent.menu.get(), RuleBusScreen::new, STYLES + "rule_bus.json");
			InitScreens.<HarvestPlaneMenu, HarvestPlaneScreen>register(event, FarmingContent.menu.get(),
					HarvestPlaneScreen::new, HarvestPlaneScreen.STYLE);
		});
	}
}
