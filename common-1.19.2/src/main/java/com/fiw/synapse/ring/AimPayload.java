package com.fiw.synapse.ring;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.codec.SynapsePayload;

/** Server to client: what only the server knows about the block a ring wearer looks at. Sent when it changes. */
public record AimPayload(BlockPos pos, Kind kind) implements SynapsePayload {
	public static final AimPayload NOTHING = new AimPayload(BlockPos.ZERO, Kind.NOTHING);
	public static final Type<AimPayload> TYPE = new Type<>(AppliedSynapse.id("ring_aim"));
	public static final BufCodec<FriendlyByteBuf, AimPayload> STREAM_CODEC = SynapsePayload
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

	private void write(FriendlyByteBuf buf) {
		buf.writeBlockPos(pos);
		buf.writeEnum(kind);
	}

	private static AimPayload read(FriendlyByteBuf buf) {
		return new AimPayload(buf.readBlockPos(), buf.readEnum(Kind.class));
	}

	@Override
	public Type<AimPayload> type() {
		return TYPE;
	}
}
