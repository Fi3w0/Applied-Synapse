package com.fiw.synapse.ring;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;

import appeng.api.networking.IGrid;
import appeng.api.stacks.GenericStack;

/** Server to client: a craft this ring wearer asked for has finished, for a popup on the ME HUD. */
public record CraftDonePayload(GenericStack output) implements CustomPacketPayload {
	public static final Type<CraftDonePayload> TYPE = new Type<>(AppliedSynapse.id("craft_done"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CraftDonePayload> STREAM_CODEC = GenericStack.STREAM_CODEC
			.map(CraftDonePayload::new, CraftDonePayload::output);

	/** Tells the player if their ring shows the ME HUD of this network right now. */
	public static void send(ServerPlayer player, IGrid grid, GenericStack output) {
		WornStack worn = Rings.worn(player);
		if (worn == null || player.connection == null || !MeRingItem.active(worn.stack(), RingCard.HUD)) {
			return;
		}
		RingLink link = RingLink.check(player, worn.stack());
		if (link.online() && link.grid() == grid) {
			player.connection.send(new ClientboundCustomPayloadPacket(new CraftDonePayload(output)));
		}
	}

	@Override
	public Type<CraftDonePayload> type() {
		return TYPE;
	}
}
