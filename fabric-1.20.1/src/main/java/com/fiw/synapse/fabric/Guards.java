package com.fiw.synapse.fabric;

import com.fiw.synapse.AppliedSynapse;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.resources.ResourceLocation;

/** The order of our listeners: who may touch a block is asked before AE2 or anybody else acts on the click. */
public final class Guards {
	public static final ResourceLocation GUARD = AppliedSynapse.id("guard");
	public static final ResourceLocation AFTER_GUARDS = AppliedSynapse.id("after_guards");
	/** Behind everybody else, so that a mod that protects land has had its say. */
	public static final ResourceLocation LAST = AppliedSynapse.id("last");

	static {
		order(UseBlockCallback.EVENT);
		order(AttackBlockCallback.EVENT);
		order(PlayerBlockBreakEvents.BEFORE);
	}

	private static void order(Event<?> event) {
		event.addPhaseOrdering(GUARD, AFTER_GUARDS);
		event.addPhaseOrdering(AFTER_GUARDS, Event.DEFAULT_PHASE);
		event.addPhaseOrdering(Event.DEFAULT_PHASE, LAST);
	}

	private Guards() {
	}
}
