package com.fiw.synapse.scanner;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the problems to outline around the player, in the player's dimension. The
 * client draws them for {@code validTicks} ticks unless a newer list arrives first.
 */
public record ScannerOutlinesPayload(int validTicks, List<ProblemBox> boxes) implements CustomPacketPayload {
	public static final int MAX_BOXES = 1024;
	public static final Type<ScannerOutlinesPayload> TYPE = new Type<>(AppliedSynapse.id("scanner_outlines"));

	private static final StreamCodec<ByteBuf, ProblemBox> BOX = StreamCodec.of(
			(buf, box) -> {
				ByteBufCodecs.VAR_INT.encode(buf, box.kind().ordinal());
				buf.writeInt(box.minX());
				buf.writeInt(box.minY());
				buf.writeInt(box.minZ());
				buf.writeInt(box.maxX());
				buf.writeInt(box.maxY());
				buf.writeInt(box.maxZ());
			},
			buf -> new ProblemBox(ProblemKind.byId(ByteBufCodecs.VAR_INT.decode(buf)), buf.readInt(), buf.readInt(),
					buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()));

	public static final StreamCodec<RegistryFriendlyByteBuf, ScannerOutlinesPayload> STREAM_CODEC = StreamCodec
			.composite(
					ByteBufCodecs.VAR_INT, ScannerOutlinesPayload::validTicks,
					BOX.apply(ByteBufCodecs.list(MAX_BOXES)), ScannerOutlinesPayload::boxes,
					ScannerOutlinesPayload::new);

	public static final ScannerOutlinesPayload CLEAR = new ScannerOutlinesPayload(0, List.of());

	@Override
	public Type<ScannerOutlinesPayload> type() {
		return TYPE;
	}
}
