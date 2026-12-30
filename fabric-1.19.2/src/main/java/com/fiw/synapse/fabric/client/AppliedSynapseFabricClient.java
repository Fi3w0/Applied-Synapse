package com.fiw.synapse.fabric.client;

import java.util.concurrent.CompletableFuture;

import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.integration.adapter.FtbChunksAdapter;
import com.fiw.synapse.client.integration.adapter.XaeroAdapter;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.client.AppliedSynapseClient;
import com.fiw.synapse.client.DeviceMarker;
import com.fiw.synapse.client.holo.HoloTerminalRenderer;
import com.fiw.synapse.client.scanner.ScannerOutlines;
import com.fiw.synapse.codec.NetBridge;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.fabric.Payloads;
import com.fiw.synapse.fabric.ScannerRegistration;
import com.fiw.synapse.fabric.client.model.SpecialModels;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.terminal.TerminalContent;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

import appeng.api.util.AEColor;
import appeng.client.render.StaticItemColor;

/** Client start on Fabric. Not loaded on a dedicated server. Registration and event wiring only. */
public final class AppliedSynapseFabricClient {
	public static void register() {
		AppliedSynapseClient.init();
		packets();
		SpecialModels.register();
		MachineModels.register();
		BlockEntityRenderers.register(HoloContent.blockEntity.get(), HoloTerminalRenderer::new);
		// Forge reads this from the model files.
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), StockContent.block.get(), PlushContent.fi3w0Plush.get(),
				PlushContent.pufferfishPlush.get());
		ColorProviderRegistry.ITEM.register(new StaticItemColor(AEColor.TRANSPARENT),
				TerminalContent.emitterTerminal.get(), CommunityContent.item.get(), FarmingContent.plane.get(),
				BusContent.exportBus.get(), BusContent.importBus.get(), BusContent.storageBus.get());
		Screens.register();
		WrappedTooltips.register();
		RingClientRegistration.register();
		maps();
		ScannerRegistration.clientOutlines = ScannerOutlines::receive;
		WorldRenderEvents.LAST.register(context -> {
			ScannerOutlines.render(new PoseStack());
			DeviceMarker.render(new PoseStack());
		});
		// Not on leaving: the game then throws away what waits to be run.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
			ScannerOutlines.clear();
			DeviceMarker.clear();
		}));
	}

	/** JourneyMap, JEI, Jade and Mod Menu find their classes through fabric.mod.json. */
	private static void maps() {
		var mods = FabricLoader.getInstance();
		if (mods.isModLoaded("ftbchunks")) {
			FtbChunksAdapter.register();
		}
		if (mods.isModLoaded("xaerominimap")) {
			NetworkMapView.markMapModPresent();
			XaeroAdapter.register();
		}
		if (mods.isModLoaded("journeymap")) {
			NetworkMapView.markMapModPresent();
		}
	}

	private static void packets() {
		Payloads.localPlayer = () -> Minecraft.getInstance().player;
		NetBridge.setToServer(payload -> ClientPlayNetworking.send(Payloads.CHANNEL, Payloads.write(payload)));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.CHANNEL, (client, handler, buffer, sender) -> {
			Runnable work = Payloads.fromServer(buffer);
			if (work != null) {
				client.execute(work);
			}
		});
		ClientLoginNetworking.registerGlobalReceiver(Payloads.LOGIN, (client, handler, buffer, listeners) -> {
			var answer = PacketByteBufs.create();
			answer.writeVarInt(Payloads.VERSION);
			return CompletableFuture.completedFuture(answer);
		});
	}

	private AppliedSynapseFabricClient() {
	}
}
