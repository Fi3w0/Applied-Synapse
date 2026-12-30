package com.fiw.synapse.bus;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;
import net.minecraft.world.entity.player.Player;

/** Client to server: a button on the open Rule bus screen. */
public record RuleBusPayload(int containerId, Op op) implements PlayerPayload {
	public static final Type<RuleBusPayload> TYPE = new Type<>(AppliedSynapse.id("rule_bus"));
	public static final BufCodec<FriendlyByteBuf, RuleBusPayload> STREAM_CODEC = BufCodec.composite(
			BufCodecs.VAR_INT, RuleBusPayload::containerId,
			EnumCodecs.of(Op.class), RuleBusPayload::op,
			RuleBusPayload::new);

	public enum Op {
		/** On and off, not a toggle: two players on one screen must not undo each other. */
		BOUND_ON, BOUND_OFF,
		/** The rest open another screen: the Rule Filter's or the Regulator Card's. */
		EDIT_FILTER, EDIT_REGULATOR
	}

	@Override
	public Type<RuleBusPayload> type() {
		return TYPE;
	}

	@Override
	public void apply(Player player) {
		RuleBusMenu menu = OpenMenu.of(player, RuleBusMenu.class, containerId);
		if (menu != null) {
			menu.apply(player, op);
		}
	}
}
