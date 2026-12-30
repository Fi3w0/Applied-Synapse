package com.fiw.synapse.forge;

import java.util.function.Consumer;

import com.fiw.synapse.scanner.NetworkScannerItem;
import com.fiw.synapse.scanner.ScannerCommand;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.scanner.ScannerMemory;
import com.fiw.synapse.scanner.ScannerOutlinesPayload;
import com.fiw.synapse.scanner.ScannerRun;

import net.minecraft.server.level.ServerPlayer;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Registry entries, payload, command and events of the Network Scanner. The client handler of
 * the outline payload is registered by the client entry point.
 */
public final class ScannerRegistration {
	public static Consumer<ScannerOutlinesPayload> clientOutlines;
	private static final String NAME = "network_scanner";

	static void register(IEventBus bus) {
		ScannerContent.scanner = Registers.item(NAME, NetworkScannerItem::new);
		Payloads.playToClientClass(ScannerOutlinesPayload.class, ScannerOutlinesPayload.STREAM_CODEC, payload -> {
			if (clientOutlines != null) {
				clientOutlines.accept(payload);
			}
		});
		MinecraftForge.EVENT_BUS.addListener(ScannerRegistration::playerTick);
		MinecraftForge.EVENT_BUS.addListener(ScannerRegistration::commands);
		MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> ScannerMemory.clear());
	}

	private static void playerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
			ScannerRun.tick(player);
		}
	}

	private static void commands(RegisterCommandsEvent event) {
		ScannerCommand.register(event.getDispatcher());
	}

	private ScannerRegistration() {
	}
}
