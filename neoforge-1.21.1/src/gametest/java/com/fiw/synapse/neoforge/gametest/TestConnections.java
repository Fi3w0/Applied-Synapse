package com.fiw.synapse.neoforge.gametest;

import java.util.HashSet;
import java.util.UUID;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.mojang.authlib.GameProfile;

import net.minecraft.network.PacketSendListener;
import io.netty.channel.embedded.EmbeddedChannel;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import net.neoforged.neoforge.network.registration.ChannelAttributes;

/** Connections of test players: nobody answers at the other end. */
final class TestConnections {
	/**
	 * A connection that takes the packets of every mod, like that of a client with the same mods.
	 * NeoForge refuses to send a packet its client did not announce, and other mods (Curios) send
	 * theirs the moment a player joins. NeoForge's own stay refused: a client that takes its config
	 * packets must have logged in through its configuration phase.
	 */
	static Connection open() {
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		connection.channel().attr(ChannelAttributes.ADHOC_CHANNELS).set(new HashSet<>() {
			@Override
			public boolean contains(Object channel) {
				return channel instanceof ResourceLocation id && !id.getNamespace().equals("neoforge");
			}
		});
		return connection;
	}

	/** A player on the server's player list who takes the packets of every mod; {@code sent} gets ours. */
	static ServerPlayer join(GameTestHelper helper, String name, Consumer<CustomPacketPayload> sent) {
		var server = helper.getLevel().getServer();
		var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(),
				cookie.clientInformation());
		Connection connection = open();
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		player.connection = new ServerGamePacketListenerImpl(server, connection, player, cookie) {
			@Override
			public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
				if (packet instanceof ClientboundCustomPayloadPacket custom) {
					sent.accept(custom.payload());
				}
			}
		};
		return player;
	}

	private TestConnections() {
	}
}
