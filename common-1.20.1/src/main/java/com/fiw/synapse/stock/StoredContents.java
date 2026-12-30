package com.fiw.synapse.stock;

import java.util.List;

import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.codec.SavedKeys;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.FriendlyByteBuf;

import appeng.api.stacks.AEKey;

/** Items or fluids held inside a Stock Keeper, as saved in the world and on the dropped block. */
public record StoredContents(List<Entry> entries) {
	public static final Codec<StoredContents> CODEC = LenientCodecs.list(Entry.CODEC, Integer.MAX_VALUE)
			.xmap(StoredContents::new, StoredContents::entries);
	public static final BufCodec<FriendlyByteBuf, StoredContents> STREAM_CODEC = BufCodecs
			.fromCodecWithRegistries(CODEC);

	public record Entry(AEKey key, long amount) {
		private static final Codec<AEKey> KEY_CODEC = Codec.of(SavedKeys.KEY, new Decoder<AEKey>() {
			@Override
			public <T> DataResult<Pair<AEKey, T>> decode(DynamicOps<T> ops, T input) {
				var generic = SavedKeys.KEY.decode(ops, input);
				if (generic.result().isPresent()) {
					return generic;
				}
				return SavedKeys.ITEM_KEY.decode(ops, input).map(pair -> pair.mapFirst(key -> (AEKey) key));
			}
		});

		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				KEY_CODEC.fieldOf("key").forGetter(Entry::key),
				Codec.LONG.fieldOf("amount").forGetter(Entry::amount))
				.apply(i, Entry::new));
	}
}
