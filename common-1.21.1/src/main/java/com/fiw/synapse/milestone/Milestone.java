package com.fiw.synapse.milestone;

import java.util.Locale;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The advancements for something a player did with the mod; those for getting an item need no code. */
public enum Milestone {
	RING_WORN,
	TOTEM_BACKUP,
	LOCKDOWN,
	TIMBER,
	PUFFERFISH;

	/** The only criterion of these advancements. */
	private static final String CRITERION = "done";

	public ResourceLocation id() {
		return ResourceLocation.fromNamespaceAndPath(AppliedSynapse.MOD_ID, "main/" + name().toLowerCase(Locale.ROOT));
	}

	/** Gives the advancement. Nothing happens when the player has it or a data pack took it out. */
	public void reach(@Nullable Player player) {
		if (player instanceof ServerPlayer reached) {
			var advancement = reached.level().getServer().getAdvancements().get(id());
			if (advancement != null) {
				reached.getAdvancements().award(advancement, CRITERION);
			}
		}
	}

	/** For what a machine did for its owner, if they are online. */
	public void reach(MinecraftServer server, @Nullable UUID owner) {
		if (owner != null) {
			reach(server.getPlayerList().getPlayer(owner));
		}
	}
}
