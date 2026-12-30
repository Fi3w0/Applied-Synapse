package com.fiw.synapse.gametest;

import org.jetbrains.annotations.Nullable;

import com.mojang.authlib.GameProfile;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;

/** A player without a connection. Fabric has none on this version. Tests may extend it. */
public class TestPlayer extends ServerPlayer {
	public TestPlayer(ServerLevel level, GameProfile profile) {
		super(level.getServer(), level, profile, null);
		connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), this) {
			@Override
			public void send(Packet<?> packet) {
			}

			@Override
			public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
			}
		};
	}

	@Override
	public void tick() {
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return true;
	}
}
