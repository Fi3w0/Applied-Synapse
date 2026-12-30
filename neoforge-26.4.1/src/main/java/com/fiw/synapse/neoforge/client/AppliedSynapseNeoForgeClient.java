package com.fiw.synapse.neoforge.client;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.item.SpinningItemModel;
import com.fiw.synapse.client.DeviceMarker;
import com.fiw.synapse.client.AppliedSynapseClient;
import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.client.holo.HoloRenderState;
import com.fiw.synapse.client.holo.HoloTerminalRenderer;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.client.scanner.ScannerOutlines;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.neoforge.client.integration.IrisCompat;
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

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import com.fiw.synapse.client.WorldLines;
import com.fiw.synapse.client.integration.WorldBeacons;
import net.minecraft.util.context.ContextKey;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

import appeng.client.InitScreens;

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
		if (ModList.get().isLoaded("xaerominimap")) {
			NetworkMapView.markMapModPresent();
			XaeroAdapter.register();
		}
		if (ModList.get().isLoaded("journeymap")) {
			NetworkMapView.markMapModPresent();
		}
		if (ModList.get().isLoaded("iris")) {
			modEventBus.addListener(FMLClientSetupEvent.class, event -> IrisCompat.register());
		}
		modEventBus.addListener(RegisterClientPayloadHandlersEvent.class, event -> event.register(
				ScannerOutlinesPayload.TYPE, (payload, context) -> ScannerOutlines.receive(payload)));
		var outlines = new ContextKey<java.util.List<WorldLines.Pass>>(AppliedSynapse.id("outlines"));
		NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, event -> {
			var passes = new java.util.ArrayList<WorldLines.Pass>();
			ScannerOutlines.extract(passes);
			DeviceMarker.extract(passes);
			WorldBeacons.extract(passes);
			event.getRenderState().setRenderData(outlines, passes);
		});
		NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, event -> {
			var state = event.getLevelRenderState();
			var passes = state.getRenderData(outlines);
			if (passes != null) {
				for (var pass : passes) {
					WorldLines.draw(event.getPoseStack(), event.getSubmitNodeCollector(), state.cameraRenderState.pos, pass);
				}
			}
		});
		NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
			ScannerOutlines.clear();
			DeviceMarker.clear();
		});
		modEventBus.addListener(RegisterEvent.class, event -> {
			event.register(ClientRegistries.ITEM_MODEL_TYPE,
					helper -> helper.register(AppliedSynapse.id("spinning"), SpinningItemModel.Unbaked.CODEC));
			event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, helper -> helper.register(
					BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(HoloContent.blockEntity.get()),
					(BlockEntityRendererProvider<HoloTerminalBlockEntity, HoloRenderState>) HoloTerminalRenderer::new));
			event.register(ClientRegistries.MENU_SCREEN, helper -> {
				InitScreens.ScreenRegistrar screens = (menuType, constructor) -> helper
						.register(BuiltInRegistries.MENU.getKey(menuType), constructor);
				InitScreens.register(screens, StockContent.menu.get(), StockKeeperScreen::new, STYLES + "stock_keeper.json");
				InitScreens.register(screens, RingContent.feedMenu.get(), FeedScreen::new, STYLES + "auto_feed.json");
				InitScreens.register(screens, RingContent.ringFeedMenu.get(), FeedScreen::new, STYLES + "auto_feed.json");
				InitScreens.register(screens, FilterContent.menu.get(), RuleFilterScreen::new, STYLES + "rule_filter.json");
				InitScreens.register(screens, FilterContent.busMenu.get(), RuleFilterScreen::new, STYLES + "rule_filter.json");
				InitScreens.register(screens, CardContent.regulatorMenu.get(), RegulatorScreen::new, STYLES + "regulator.json");
				InitScreens.register(screens, CardContent.busRegulatorMenu.get(), RegulatorScreen::new, STYLES + "regulator.json");
				InitScreens.register(screens, TerminalContent.emitterMenu.get(), EmitterTerminalScreen::new, STYLES + "emitter_terminal.json");
				InitScreens.register(screens, P2PContent.managerMenu.get(), P2PManagerScreen::new, STYLES + "p2p_manager.json");
				InitScreens.register(screens, CraftingQueueContent.menu.get(), CraftingQueueScreen::new, STYLES + "crafting_queue.json");
				InitScreens.register(screens, BusContent.menu.get(), RuleBusScreen::new, STYLES + "rule_bus.json");
				InitScreens.<HarvestPlaneMenu, HarvestPlaneScreen>register(screens, FarmingContent.menu.get(),
						HarvestPlaneScreen::new, HarvestPlaneScreen.STYLE);
			});
		});
	}
}
