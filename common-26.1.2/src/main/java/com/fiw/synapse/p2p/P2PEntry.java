package com.fiw.synapse.p2p;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.fiw.synapse.core.DeviceText;
import com.fiw.synapse.core.NamedOrder;
import com.fiw.synapse.core.p2p.P2PFrequency;
import com.fiw.synapse.grid.DeviceRow;
import com.fiw.synapse.grid.PartTarget;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;

/** One P2P tunnel entry synced from the server to the P2P Manager Card screen. */
public record P2PEntry(
		PartTarget target,
		Item item,
		String customName,
		short frequency,
		boolean output,
		int linkedOutputs,
		boolean hasMatchingInput,
		boolean active) implements DeviceRow {
	public static final StreamCodec<RegistryFriendlyByteBuf, P2PEntry> STREAM_CODEC = StreamCodec.composite(
			PartTarget.STREAM_CODEC, P2PEntry::target,
			ByteBufCodecs.registry(Registries.ITEM), P2PEntry::item,
			ByteBufCodecs.stringUtf8(DeviceText.MAX_NAME_LENGTH), P2PEntry::customName,
			ByteBufCodecs.SHORT, P2PEntry::frequency,
			ByteBufCodecs.BOOL, P2PEntry::output,
			ByteBufCodecs.VAR_INT, P2PEntry::linkedOutputs,
			ByteBufCodecs.BOOL, P2PEntry::hasMatchingInput,
			ByteBufCodecs.BOOL, P2PEntry::active,
			P2PEntry::new);

	private static final Comparator<P2PEntry> BY_LINK = Comparator
			.comparing((P2PEntry e) -> !e.isBound())
			.thenComparingInt(e -> Short.toUnsignedInt(e.frequency()))
			.thenComparing(P2PEntry::output);

	/** Rows by frequency, inputs first, then by name, dimension and place. */
	public static List<P2PEntry> sorted(List<P2PEntry> rows) {
		Map<Item, String> names = new HashMap<>();
		return NamedOrder.sorted(rows, BY_LINK, row -> row.customName.isEmpty()
				? names.computeIfAbsent(row.item, item -> row.defaultName())
				: row.customName,
				Comparator.comparing(P2PEntry::target, PartTarget.ORDER));
	}

	public boolean isBound() {
		return frequency != P2PFrequency.UNBOUND;
	}

	/** Whether the row has what was typed in the search box: a name, a frequency, or "input" or "output" in either language. */
	@Override
	public boolean matches(String query) {
		return DeviceText.matches(query, displayName(), defaultName(), P2PFrequency.format(frequency))
				|| role(output ? "output" : "input", query)
				|| role(Component.translatable("gui.applied_synapse.p2p_manager.search_" + (output ? "output" : "input"))
						.getString(), query);
	}

	private static boolean role(String word, String query) {
		return word.toLowerCase(Locale.ROOT).startsWith(query.strip().toLowerCase(Locale.ROOT));
	}
}
