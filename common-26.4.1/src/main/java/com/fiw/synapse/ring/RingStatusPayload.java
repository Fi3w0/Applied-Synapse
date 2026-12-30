package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client, when a ring update finds something changed: the worn ring's state, and for the ME HUD card the
 * network and supply readouts and the team marks in the player's dimension.
 *
 * @param boot the ring was just put on: play the boot sequence
 * @param cards bit {@code 1 << ordinal} for each active {@link RingCard}
 */
public record RingStatusPayload(boolean worn, boolean boot, RingStatus status, double energy, double maxEnergy,
		boolean creative, int cards, boolean canLockdown, boolean lockdown, RingOptions options,
		List<Waypoint> waypoints, @Nullable NetworkView network, List<MarkView> marks,
		@Nullable GlobalPos linkTarget) implements CustomPacketPayload {
	public static final Type<RingStatusPayload> TYPE = new Type<>(AppliedSynapse.id("ring_status"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RingStatusPayload> STREAM_CODEC = CustomPacketPayload
			.codec(RingStatusPayload::write, RingStatusPayload::read);
	public static final RingStatusPayload REMOVED = new RingStatusPayload(false, false, RingStatus.UNLINKED, 0, 0,
			false, 0, false, false, RingOptions.DEFAULT, List.of(), null, List.of(), null);

	/** The network readouts of the ME HUD card. Supply counts are of the stored items. */
	public record NetworkView(double energy, double maxEnergy, int cells, int fullCells, int busyCpus, int cpus,
			int problems, long food, long arrows, long rockets, long totems) {
	}

	public record MarkView(String owner, BlockPos pos) {
	}

	public boolean active(RingCard card) {
		return (cards & 1 << card.ordinal()) != 0;
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeBoolean(worn);
		buf.writeBoolean(boot);
		buf.writeEnum(status);
		buf.writeDouble(energy);
		buf.writeDouble(maxEnergy);
		buf.writeBoolean(creative);
		buf.writeVarInt(cards);
		buf.writeBoolean(canLockdown);
		buf.writeBoolean(lockdown);
		RingOptions.STREAM_CODEC.encode(buf, options);
		Waypoint.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, waypoints);
		buf.writeBoolean(network != null);
		if (network != null) {
			buf.writeDouble(network.energy());
			buf.writeDouble(network.maxEnergy());
			buf.writeVarInt(network.cells());
			buf.writeVarInt(network.fullCells());
			buf.writeVarInt(network.busyCpus());
			buf.writeVarInt(network.cpus());
			buf.writeVarInt(network.problems());
			buf.writeVarLong(network.food());
			buf.writeVarLong(network.arrows());
			buf.writeVarLong(network.rockets());
			buf.writeVarLong(network.totems());
		}
		buf.writeVarInt(marks.size());
		for (MarkView mark : marks) {
			buf.writeUtf(mark.owner(), 64);
			buf.writeBlockPos(mark.pos());
		}
		buf.writeBoolean(linkTarget != null);
		if (linkTarget != null) {
			buf.writeGlobalPos(linkTarget);
		}
	}

	private static RingStatusPayload read(RegistryFriendlyByteBuf buf) {
		boolean worn = buf.readBoolean();
		boolean boot = buf.readBoolean();
		RingStatus status = buf.readEnum(RingStatus.class);
		double energy = buf.readDouble();
		double maxEnergy = buf.readDouble();
		boolean creative = buf.readBoolean();
		int cards = buf.readVarInt();
		boolean canLockdown = buf.readBoolean();
		boolean lockdown = buf.readBoolean();
		RingOptions options = RingOptions.STREAM_CODEC.decode(buf);
		List<Waypoint> waypoints = Waypoint.STREAM_CODEC.apply(ByteBufCodecs.list())
				.decode(buf);
		NetworkView network = buf.readBoolean()
				? new NetworkView(buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readVarInt(),
						buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readVarLong(),
						buf.readVarLong(), buf.readVarLong())
				: null;
		int markCount = buf.readVarInt();
		List<MarkView> marks = new ArrayList<>(markCount);
		for (int i = 0; i < markCount; i++) {
			marks.add(new MarkView(buf.readUtf(64), buf.readBlockPos()));
		}
		GlobalPos linkTarget = buf.readBoolean() ? buf.readGlobalPos() : null;
		return new RingStatusPayload(worn, boot, status, energy, maxEnergy, creative, cards, canLockdown, lockdown,
				options, List.copyOf(waypoints), network, marks, linkTarget);
	}

	@Override
	public Type<RingStatusPayload> type() {
		return TYPE;
	}
}
