package com.fiw.synapse.card;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;
import net.minecraft.world.entity.player.Player;

/** Client to server: the new N of the held Regulator Card. */
public record RegulatorPayload(int containerId, int value) implements PlayerPayload {
	public static final Type<RegulatorPayload> TYPE = new Type<>(AppliedSynapse.id("regulator"));
	public static final BufCodec<FriendlyByteBuf, RegulatorPayload> STREAM_CODEC = BufCodec.composite(
			BufCodecs.VAR_INT, RegulatorPayload::containerId,
			BufCodecs.VAR_INT, RegulatorPayload::value,
			RegulatorPayload::new);

	@Override
	public Type<RegulatorPayload> type() {
		return TYPE;
	}

	@Override
	public void apply(Player player) {
		RegulatorMenu menu = OpenMenu.of(player, RegulatorMenu.class, containerId);
		if (menu != null) {
			menu.apply(value);
		}
	}
}
