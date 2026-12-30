package com.fiw.synapse.terminal;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.DeviceText;
import com.fiw.synapse.core.NamedOrder;
import com.fiw.synapse.core.emitter.EmitterKind;
import com.fiw.synapse.grid.DeviceRow;
import com.fiw.synapse.grid.PartTarget;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;

import appeng.api.stacks.AEKey;

/** One level emitter row sent from the server to the Emitter Terminal screen. */
public record EmitterEntry(
		PartTarget target,
		EmitterKind kind,
		Item item,
		String customName,
		@Nullable AEKey watched,
		long threshold,
		long upperThreshold,
		int signal,
		boolean active) implements DeviceRow {
	private static final StreamCodec<ByteBuf, EmitterKind> KIND = EnumCodecs.of(EmitterKind.class);
	private static final StreamCodec<RegistryFriendlyByteBuf, Item> ITEM = ByteBufCodecs.registry(Registries.ITEM);
	public static final StreamCodec<RegistryFriendlyByteBuf, EmitterEntry> STREAM_CODEC = StreamCodec.of(
			EmitterEntry::write, EmitterEntry::read);

	/** Rows by the name in this side's language, then by what they watch and from what amount, then by place. */
	public static List<EmitterEntry> sorted(List<EmitterEntry> rows) {
		Map<Item, String> names = new HashMap<>();
		Map<EmitterEntry, String> watched = new HashMap<>();
		return NamedOrder.sorted(rows, (a, b) -> 0, row -> row.customName.isEmpty()
				? names.computeIfAbsent(row.item, item -> row.defaultName())
				: row.customName,
				Comparator.comparing((EmitterEntry row) -> watched.computeIfAbsent(row, EmitterEntry::targetLabel))
						.thenComparingLong(EmitterEntry::threshold)
						.thenComparing(EmitterEntry::target, PartTarget.ORDER));
	}

	/** Whether the row has what was typed in the search box. */
	@Override
	public boolean matches(String query) {
		return DeviceText.matches(query, displayName(), defaultName(), targetLabel(), kind.id());
	}

	/** What the emitter watches, or empty. */
	public String targetLabel() {
		return watched != null ? watched.getDisplayName().getString() : kind == EmitterKind.ENERGY ? "AE" : "";
	}

	private static void write(RegistryFriendlyByteBuf buf, EmitterEntry entry) {
		PartTarget.STREAM_CODEC.encode(buf, entry.target);
		KIND.encode(buf, entry.kind);
		ITEM.encode(buf, entry.item);
		buf.writeUtf(entry.customName, DeviceText.MAX_NAME_LENGTH);
		AEKey.writeOptionalKey(buf, entry.watched);
		buf.writeVarLong(entry.threshold);
		buf.writeVarLong(entry.upperThreshold);
		buf.writeByte(entry.signal);
		buf.writeBoolean(entry.active);
	}

	private static EmitterEntry read(RegistryFriendlyByteBuf buf) {
		return new EmitterEntry(PartTarget.STREAM_CODEC.decode(buf), KIND.decode(buf), ITEM.decode(buf),
				buf.readUtf(DeviceText.MAX_NAME_LENGTH), AEKey.readOptionalKey(buf), buf.readVarLong(),
				buf.readVarLong(), buf.readByte(), buf.readBoolean());
	}
}
