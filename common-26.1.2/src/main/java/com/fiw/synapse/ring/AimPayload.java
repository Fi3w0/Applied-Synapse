package com.fiw.synapse.ring;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: what only the server knows about the block a ring wearer looks at. Sent when it changes. */
public record AimPayload(BlockPos pos, Kind kind) implements CustomPacketPayload {
	public static final AimPayload NOTHING = new AimPayload(BlockPos.ZERO, Kind.NOTHING);
	public static final Type<AimPayload> TYPE = new Type<>(AppliedSynapse.id("ring_aim"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AimPayload> STREAM_CODEC = CustomPacketPayload
			.codec(AimPayload::write, AimPayload::read);

	public enum Kind {
		NOTHING,
		/** A network device that works. */
		ONLINE,
		NO_POWER,
		NO_CHANNEL,
		/** Part of a crafting CPU at work. */
		CRAFTING,
		/** A Harvesting Plane of the ring's network harvests what grows here. */
		HARVEST,
		/** A device with a problem on the ring's network. */
		PROBLEM
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeBlockPos(pos);
		buf.writeEnum(kind);
	}

	private static AimPayload read(RegistryFriendlyByteBuf buf) {
		return new AimPayload(buf.readBlockPos(), buf.readEnum(Kind.class));
	}

	@Override
	public Type<AimPayload> type() {
		return TYPE;
	}
}
