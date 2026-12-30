package com.fiw.synapse.stock;

import java.util.List;

import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.codec.SavedKeys;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/** Items or fluids held inside a Stock Keeper, as saved in the world and on the dropped block. */
public record StoredContents(List<Entry> entries) {
	public static final Codec<StoredContents> CODEC = LenientCodecs.list(Entry.CODEC, Integer.MAX_VALUE)
			.xmap(StoredContents::new, StoredContents::entries);
	public static final StreamCodec<RegistryFriendlyByteBuf, StoredContents> STREAM_CODEC = ByteBufCodecs
			.fromCodecWithRegistries(CODEC);

	public record Entry(AEKey key, long amount) {
		/**
		 * Writes AE2's generic key. Reads it too, and reads the item-only keys of saves made before
		 * fluid support (no {@link AEKey#TYPE_FIELD}). AE2's generic codec never fails (it turns
		 * what it cannot read into a "missing content" item), so the format is told by that field.
		 */
		private static final Codec<AEKey> KEY_CODEC = Codec.of(AEKey.CODEC, new Decoder<AEKey>() {
			@Override
			public <T> DataResult<Pair<AEKey, T>> decode(DynamicOps<T> ops, T input) {
				if (ops.get(input, AEKey.TYPE_FIELD).result().isEmpty()) {
					var legacy = AEItemKey.CODEC.decode(ops, input);
					if (legacy.isSuccess()) {
						return legacy.map(pair -> pair.mapFirst(key -> (AEKey) key));
					}
				}
				return SavedKeys.KEY.decode(ops, input);
			}
		});

		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				KEY_CODEC.fieldOf("key").forGetter(Entry::key),
				Codec.LONG.fieldOf("amount").forGetter(Entry::amount))
				.apply(i, Entry::new));
	}
}
