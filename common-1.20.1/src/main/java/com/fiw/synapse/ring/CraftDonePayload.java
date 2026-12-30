package com.fiw.synapse.ring;

import com.fiw.synapse.codec.BufCodecs;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.codec.NetBridge;
import com.fiw.synapse.codec.SynapsePayload;
import net.minecraft.server.level.ServerPlayer;

import appeng.api.networking.IGrid;
import appeng.api.stacks.GenericStack;

/** Server to client: a craft this ring wearer asked for has finished, for a popup on the ME HUD. */
public record CraftDonePayload(GenericStack output) implements SynapsePayload {
	public static final Type<CraftDonePayload> TYPE = new Type<>(AppliedSynapse.id("craft_done"));
	public static final BufCodec<FriendlyByteBuf, CraftDonePayload> STREAM_CODEC = BufCodecs.GENERIC_STACK
			.map(CraftDonePayload::new, CraftDonePayload::output);

	/** Tells the player if their ring shows the ME HUD of this network right now. */
	public static void send(ServerPlayer player, IGrid grid, GenericStack output) {
		WornStack worn = Rings.worn(player);
		if (worn == null || player.connection == null || !MeRingItem.active(worn.stack(), RingCard.HUD)) {
			return;
		}
		RingLink link = RingLink.check(player, worn.stack());
		if (link.online() && link.grid() == grid) {
			NetBridge.sendToPlayer(player, new CraftDonePayload(output));
		}
	}

	@Override
	public Type<CraftDonePayload> type() {
		return TYPE;
	}
}
