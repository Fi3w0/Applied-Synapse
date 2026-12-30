package com.fiw.synapse.fabric;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.codec.NetBridge;
import com.fiw.synapse.machine.PlayerPayload;

import io.netty.buffer.Unpooled;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Sends the mod's packets over one channel under one network version, each with its number first. */
public final class Payloads {
	public static final int VERSION = 2;
	public static final ResourceLocation CHANNEL = AppliedSynapse.id("main");
	/** Asked at login: a client with another network version could not read our packets. */
	public static final ResourceLocation LOGIN = AppliedSynapse.id("version");
	/** Set by the client entry point: the player in front of the screen. */
	public static Supplier<Player> localPlayer = () -> null;

	private record Kind<P>(BufCodec<? super FriendlyByteBuf, P> codec, Consumer<P> onClient,
			BiConsumer<P, ServerPlayer> onServer) {
		void encode(FriendlyByteBuf buffer, Object payload) {
			@SuppressWarnings("unchecked")
			P mine = (P) payload;
			codec.encode(buffer, mine);
		}

		/** Reads the packet now, on the network thread, and gives back what to do with it in the game. */
		Runnable fromServer(FriendlyByteBuf buffer) {
			if (onClient == null) {
				return null;
			}
			P payload = codec.decode(buffer);
			return () -> onClient.accept(payload);
		}

		Runnable fromClient(FriendlyByteBuf buffer, ServerPlayer sender) {
			if (onServer == null) {
				return null;
			}
			P payload = codec.decode(buffer);
			return () -> onServer.accept(payload, sender);
		}
	}

	/** By their number on the channel. */
	private static final List<Kind<?>> KINDS = new ArrayList<>();
	private static final Map<Class<?>, Integer> NUMBERS = new HashMap<>();

	static void init() {
		NetBridge.setToPlayer((player, payload) -> ServerPlayNetworking.send(player, CHANNEL, write(payload)));
		ServerPlayNetworking.registerGlobalReceiver(CHANNEL, (server, player, handler, buffer, sender) -> {
			int number = buffer.readUnsignedByte();
			Runnable work = number < KINDS.size() ? KINDS.get(number).fromClient(buffer, player) : null;
			if (work != null) {
				server.execute(work);
			}
		});
		ServerLoginConnectionEvents.QUERY_START.register((handler, server, sender, synchronizer) ->
				sender.sendPacket(LOGIN, PacketByteBufs.empty()));
		ServerLoginNetworking.registerGlobalReceiver(LOGIN, (server, handler, understood, buffer, synchronizer, sender) -> {
			if (!understood) {
				handler.disconnect(Component.literal("This server needs Applied Synapse on the client."));
			} else if (buffer.readVarInt() != VERSION) {
				handler.disconnect(Component.literal("The server has another version of Applied Synapse."));
			}
		});
	}

	/** Reads a packet from the server on the network thread; the answer is run in the game. Null for nothing to do. */
	public static Runnable fromServer(FriendlyByteBuf buffer) {
		int number = buffer.readUnsignedByte();
		return number < KINDS.size() ? KINDS.get(number).fromServer(buffer) : null;
	}

	/** One packet as it goes over the channel. */
	public static FriendlyByteBuf write(Object payload) {
		Integer number = NUMBERS.get(payload.getClass());
		if (number == null) {
			throw new IllegalArgumentException("Not a packet of this mod: " + payload.getClass().getName());
		}
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeByte(number);
		KINDS.get(number).encode(buffer, payload);
		return buffer;
	}

	public static <P extends PlayerPayload> void toServer(Class<P> cls, BufCodec<? super FriendlyByteBuf, P> codec) {
		playToServerClass(cls, codec, (payload, player) -> payload.apply(player));
	}

	public static <P extends PlayerPayload> void toClient(Class<P> cls, BufCodec<? super FriendlyByteBuf, P> codec) {
		playToClientClass(cls, codec, payload -> {
			Player player = localPlayer.get();
			if (player != null) {
				payload.apply(player);
			}
		});
	}

	public static <P> void playToClientClass(Class<P> cls, BufCodec<? super FriendlyByteBuf, P> codec,
			Consumer<P> handler) {
		add(cls, new Kind<>(codec, handler, null));
	}

	public static <P> void playToServerClass(Class<P> cls, BufCodec<? super FriendlyByteBuf, P> codec,
			BiConsumer<P, ServerPlayer> handler) {
		add(cls, new Kind<>(codec, null, handler));
	}

	private static void add(Class<?> cls, Kind<?> kind) {
		NUMBERS.put(cls, KINDS.size());
		KINDS.add(kind);
	}

	/** Reads what one packet of the channel holds, its number first. */
	public static Object read(FriendlyByteBuf buffer) {
		return KINDS.get(buffer.readUnsignedByte()).codec().decode(buffer);
	}

	private Payloads() {
	}
}
