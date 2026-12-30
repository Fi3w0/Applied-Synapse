package com.fiw.synapse.forge;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.codec.NetBridge;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Registers the mod's packets on one Forge SimpleChannel under one network version. */
public final class Payloads {
	private static final String VERSION = "2";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
			AppliedSynapse.id("main"),
			() -> VERSION,
			VERSION::equals,
			VERSION::equals);
	/** By their number on the channel. */
	private static final List<BufCodec<? super FriendlyByteBuf, ?>> CODECS = new ArrayList<>();

	static void init() {
		NetBridge.setToPlayer((player, payload) -> CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload));
		NetBridge.setToServer(CHANNEL::sendToServer);
	}

	public static <P extends PlayerPayload> void toServer(Class<P> cls,
			BufCodec<? super FriendlyByteBuf, P> codec) {
		playToServerClass(cls, codec, (payload, player) -> payload.apply(player));
	}

	public static <P extends PlayerPayload> void toClient(Class<P> cls,
			BufCodec<? super FriendlyByteBuf, P> codec) {
		playToClientClass(cls, codec, payload -> {
			Player player = ClientPacketAccess.localPlayer();
			if (player != null) {
				payload.apply(player);
			}
		});
	}

	public static <P> void playToClientClass(Class<P> cls,
			BufCodec<? super FriendlyByteBuf, P> codec, Consumer<P> handler) {
		int id = CODECS.size();
		CODECS.add(codec);
		CHANNEL.registerMessage(id, cls,
				(msg, buf) -> codec.encode(buf, msg),
				codec::decode,
				(msg, ctxSup) -> {
					var ctx = ctxSup.get();
					ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> handler.accept(msg)));
					ctx.setPacketHandled(true);
				},
				Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static <P> void playToServerClass(Class<P> cls,
			BufCodec<? super FriendlyByteBuf, P> codec, BiConsumer<P, ServerPlayer> handler) {
		int id = CODECS.size();
		CODECS.add(codec);
		CHANNEL.registerMessage(id, cls,
				(msg, buf) -> codec.encode(buf, msg),
				codec::decode,
				(msg, ctxSup) -> {
					var ctx = ctxSup.get();
					ctx.enqueueWork(() -> {
						ServerPlayer sender = ctx.getSender();
						if (sender != null) {
							handler.accept(msg, sender);
						}
					});
					ctx.setPacketHandled(true);
				},
				Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	/** Reads what one packet of the channel holds, its number first. */
	public static Object read(FriendlyByteBuf buffer) {
		return CODECS.get(buffer.readUnsignedByte()).decode(buffer);
	}

	private Payloads() {
	}
}
