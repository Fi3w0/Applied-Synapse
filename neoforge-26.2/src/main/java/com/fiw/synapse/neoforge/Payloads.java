package com.fiw.synapse.neoforge;

import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers the mod's packets, all under one network version. */
public final class Payloads {
	/**
	 * Server and client only connect with the same one. Raise it with every change of a packet or of the
	 * states of a block: block states are numbered, so another number of them shows wrong blocks.
	 */
	private static final String VERSION = "2";

	/** From a screen or key of a player. */
	public static <P extends PlayerPayload> void toServer(IEventBus bus, CustomPacketPayload.Type<P> type,
			StreamCodec<? super RegistryFriendlyByteBuf, P> codec) {
		bus.addListener(RegisterPayloadHandlersEvent.class, event -> registrar(event).playToServer(type, codec,
				(payload, context) -> payload.apply(context.player())));
	}

	/** For the screen a player has open. */
	public static <P extends PlayerPayload> void toClient(IEventBus bus, CustomPacketPayload.Type<P> type,
			StreamCodec<? super RegistryFriendlyByteBuf, P> codec) {
		bus.addListener(RegisterPayloadHandlersEvent.class, event -> registrar(event).playToClient(type, codec,
				(payload, context) -> payload.apply(context.player())));
	}

	public static PayloadRegistrar registrar(RegisterPayloadHandlersEvent event) {
		return event.registrar(VERSION);
	}

	private Payloads() {
	}
}
