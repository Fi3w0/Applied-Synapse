package com.fiw.synapse.gametest;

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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** Connections of test players: nobody answers at the other end. */
final class TestConnections {
	/** A connection that takes every packet; Forge asks no client what it knows. */
	static Connection open() {
		return open(packet -> {
		});
	}

	/** The same, and {@code sent} gets what our mod and AE2 send over it. */
	static Connection open(Consumer<Object> sent) {
		Connection connection = new Connection(PacketFlow.SERVERBOUND) {
			@Override
			public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
				Object payload = TestCompat.payload(packet);
				if (payload != null) {
					sent.accept(payload);
				}
			}
		};
		new EmbeddedChannel(connection);
		return connection;
	}

	/** A player on the server's player list who takes the packets of every mod; {@code sent} gets ours. */
	static ServerPlayer join(GameTestHelper helper, String name, Consumer<Object> sent) {
		var server = helper.getLevel().getServer();
		TestProfiles.ready(server);
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(), new GameProfile(UUID.randomUUID(), name), null);
		boolean[] joined = new boolean[1];
		Connection connection = open(payload -> {
			if (joined[0]) {
				sent.accept(payload);
			}
		});
		server.getPlayerList().placeNewPlayer(connection, player);
		joined[0] = true;
		return player;
	}

	/** For a player nobody plays: whatever the server sends to them is lost. */
	static ServerGamePacketListenerImpl silent(ServerPlayer player) {
		return new ServerGamePacketListenerImpl(player.getServer(), open(), player) {
			@Override
			public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
			}
		};
	}

	private TestConnections() {
	}
}
