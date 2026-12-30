package com.fiw.synapse.neoforge.gametest;

import java.util.List;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** Runs chat commands in tests and keeps what they answer. */
final class TestCommands {
	/** A source with an operator's rights; the answers go to {@code answers}. */
	static CommandSourceStack operator(ServerLevel level, List<Component> answers) {
		return source(level, LevelBasedPermissionSet.GAMEMASTER, answers);
	}

	static CommandSourceStack source(ServerLevel level, PermissionSet permissions, List<Component> answers) {
		CommandSource sink = new CommandSource() {
			@Override
			public void sendSystemMessage(Component component) {
				answers.add(component);
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		return new CommandSourceStack(sink, Vec3.ZERO, Vec2.ZERO, level, permissions, "test",
				Component.literal("test"), level.getServer(), null);
	}

	/** Runs the command; one that cannot be read fails the test. */
	static int run(ServerLevel level, String command, CommandSourceStack source) {
		try {
			return level.getServer().getCommands().getDispatcher().execute(command, source);
		} catch (CommandSyntaxException e) {
			throw new AssertionError("command failed: " + command, e);
		}
	}

	private TestCommands() {
	}
}
