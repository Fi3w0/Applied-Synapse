package com.fiw.synapse.fabric;

import java.util.function.Consumer;

import com.fiw.synapse.scanner.NetworkScannerItem;
import com.fiw.synapse.scanner.ScannerCommand;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.scanner.ScannerMemory;
import com.fiw.synapse.scanner.ScannerOutlinesPayload;
import com.fiw.synapse.scanner.ScannerRun;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import net.minecraft.server.level.ServerPlayer;

/**
 * Registry entries, payload, command and events of the Network Scanner. The client handler of
 * the outline payload is registered by the client entry point.
 */
public final class ScannerRegistration {
	public static Consumer<ScannerOutlinesPayload> clientOutlines;
	private static final String NAME = "network_scanner";

	static void register() {
		ScannerContent.scanner = Registers.item(NAME, NetworkScannerItem::new);
		Payloads.playToClientClass(ScannerOutlinesPayload.class, ScannerOutlinesPayload.STREAM_CODEC, payload -> {
			if (clientOutlines != null) {
				clientOutlines.accept(payload);
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, access, side) -> ScannerCommand.register(dispatcher));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ScannerMemory.clear());
		PlayerTicks.each(ScannerRun::tick);
	}

	private ScannerRegistration() {
	}
}
