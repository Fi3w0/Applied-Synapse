package com.fiw.synapse.gametest;

import com.mojang.authlib.GameProfile;

import net.minecraft.server.level.ServerLevel;

import net.minecraftforge.common.util.FakePlayer;

/** A player without a connection, as this loader has them. Tests may extend it. */
public class TestPlayer extends FakePlayer {
	public TestPlayer(ServerLevel level, GameProfile profile) {
		super(level, profile);
	}
}
