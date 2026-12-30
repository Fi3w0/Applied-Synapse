package com.fiw.synapse.integration;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.integration.IntrusionAlert;
import com.fiw.synapse.core.integration.NetworkMapMath;
import com.fiw.synapse.core.integration.NetworkMarker;
import com.fiw.synapse.core.integration.NetworkMarkerKind;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Server to client, synced alongside the ring status: network device markers (drives, crafting
 * CPUs, Security Station, problem devices), active problem count, and nearest base intrusion alert.
 */
public record NetworkMapPayload(boolean active, ResourceKey<Level> dimension, List<NetworkMarker> markers,
		@Nullable IntrusionAlert intrusion, int problemCount) implements CustomPacketPayload {
	/** Longest label: a name, or the lang key of a block. */
	static final int MAX_LABEL = 256;
	public static final Type<NetworkMapPayload> TYPE = new Type<>(AppliedSynapse.id("network_map"));
	public static final StreamCodec<RegistryFriendlyByteBuf, NetworkMapPayload> STREAM_CODEC = CustomPacketPayload
			.codec(NetworkMapPayload::write, NetworkMapPayload::read);
	public static final NetworkMapPayload EMPTY = new NetworkMapPayload(false, Level.OVERWORLD, List.of(), null, 0);

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeBoolean(active);
		buf.writeResourceKey(dimension);
		int count = Math.min(markers.size(), NetworkMapMath.MAX_MARKERS);
		buf.writeVarInt(count);
		for (int i = 0; i < count; i++) {
			NetworkMarker m = markers.get(i);
			buf.writeVarInt(m.x());
			buf.writeVarInt(m.y());
			buf.writeVarInt(m.z());
			buf.writeEnum(m.kind());
			buf.writeUtf(m.label(), MAX_LABEL);
		}
		buf.writeBoolean(intrusion != null);
		if (intrusion != null) {
			buf.writeUtf(intrusion.intruderName(), 64);
			buf.writeVarInt(intrusion.x());
			buf.writeVarInt(intrusion.y());
			buf.writeVarInt(intrusion.z());
		}
		buf.writeVarInt(Math.max(0, problemCount));
	}

	private static NetworkMapPayload read(RegistryFriendlyByteBuf buf) {
		boolean active = buf.readBoolean();
		ResourceKey<Level> dimension = buf.readResourceKey(Registries.DIMENSION);
		int count = Math.clamp(buf.readVarInt(), 0, NetworkMapMath.MAX_MARKERS);
		List<NetworkMarker> markers = new java.util.ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			int x = buf.readVarInt();
			int y = buf.readVarInt();
			int z = buf.readVarInt();
			NetworkMarkerKind kind = buf.readEnum(NetworkMarkerKind.class);
			String label = buf.readUtf(MAX_LABEL);
			markers.add(new NetworkMarker(x, y, z, kind, label));
		}
		IntrusionAlert intrusion = buf.readBoolean()
				? new IntrusionAlert(buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readVarInt())
				: null;
		int problemCount = Math.max(0, buf.readVarInt());
		return new NetworkMapPayload(active, dimension, List.copyOf(markers), intrusion, problemCount);
	}

	@Override
	public Type<NetworkMapPayload> type() {
		return TYPE;
	}
}
