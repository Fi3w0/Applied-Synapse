package com.fiw.synapse.neoforge;

import java.util.function.Consumer;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.scanner.NetworkScannerItem;
import com.fiw.synapse.scanner.ScannerCommand;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.scanner.ScannerMemory;
import com.fiw.synapse.scanner.ScannerOutlinesPayload;
import com.fiw.synapse.scanner.ScannerRun;

import net.minecraft.server.level.ServerPlayer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import appeng.items.tools.powered.powersink.PoweredItemCapabilities;

/**
 * Registry entries, payload, command and events of the Network Scanner. The client handler of
 * the outline payload is registered by the client entry point.
 */
public final class ScannerRegistration {
	public static Consumer<ScannerOutlinesPayload> clientOutlines;
	private static final String NAME = "network_scanner";

	static void register(IEventBus bus) {
		ScannerContent.scanner = Registers.ITEMS.registerItem(NAME, NetworkScannerItem::new);
		ScannerContent.link = Registers.component("scanner_link", GridLink.CODEC, GridLink.STREAM_CODEC,
				GridLink.NOWHERE);
		bus.addListener(ScannerRegistration::payloads);
		bus.addListener(ScannerRegistration::capabilities);
		NeoForge.EVENT_BUS.addListener(ScannerRegistration::playerTick);
		NeoForge.EVENT_BUS.addListener(ScannerRegistration::commands);
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> ScannerMemory.clear());
	}

	private static void payloads(RegisterPayloadHandlersEvent event) {
		Payloads.registrar(event).playToClient(ScannerOutlinesPayload.TYPE, ScannerOutlinesPayload.STREAM_CODEC,
				(payload, context) -> clientOutlines.accept(payload));
	}

	private static void capabilities(RegisterCapabilitiesEvent event) {
		NetworkScannerItem item = (NetworkScannerItem) ScannerContent.scanner.get();
		event.registerItem(Capabilities.EnergyStorage.ITEM,
				(stack, access) -> new PoweredItemCapabilities(stack, item), item);
	}

	private static void playerTick(PlayerTickEvent.Post event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			ScannerRun.tick(player);
		}
	}

	private static void commands(RegisterCommandsEvent event) {
		ScannerCommand.register(event.getDispatcher());
	}

	private ScannerRegistration() {
	}
}
