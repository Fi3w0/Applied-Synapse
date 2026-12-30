package com.fiw.synapse.codec;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;

/**
 * Codecs for saved item components and block data that read what they can. Minecraft drops a
 * whole item stack when one of its components fails to read, so one bad value (out of range, from
 * a newer version, edited by hand) must not fail the component.
 */
public final class LenientCodecs {
	private LenientCodecs() {
	}

	/**
	 * A list that skips elements it cannot read and keeps at most {@code max}. Written like
	 * {@code element.listOf()}.
	 */
	public static <T> Codec<List<T>> list(Codec<T> element, int max) {
		return Codec.of(element.listOf(), new Decoder<List<T>>() {
			@Override
			public <O> DataResult<Pair<List<T>, O>> decode(DynamicOps<O> ops, O input) {
				return ops.getStream(input).map(stream -> {
					List<T> out = new ArrayList<>();
					stream.forEach(value -> {
						if (out.size() < max) {
							element.parse(ops, value).result().ifPresent(out::add);
						}
					});
					return Pair.of(List.copyOf(out), ops.empty());
				});
			}
		});
	}

	/** Reads {@code fallback} for what cannot be read, and tells why. Mojang's own version never runs its callback. */
	public static <T> Codec<T> orElse(Codec<T> codec, T fallback, Consumer<String> unreadable) {
		return Codec.of(codec, new Decoder<T>() {
			@Override
			public <O> DataResult<Pair<T, O>> decode(DynamicOps<O> ops, O input) {
				DataResult<Pair<T, O>> read = codec.decode(ops, input);
				if (read.error().isEmpty()) {
					return read;
				}
				unreadable.accept(read.error().get().message());
				return DataResult.success(Pair.of(fallback, input));
			}
		});
	}

	/** A whole number moved into {@code [min, max]} when read. */
	public static Codec<Integer> clampedInt(int min, int max) {
		return Codec.INT.xmap(value -> Math.clamp(value, min, max), value -> value);
	}

	/** A string cut to {@code max} characters when read. */
	public static Codec<String> cutString(int max) {
		return Codec.STRING.xmap(text -> text.length() > max ? text.substring(0, max) : text, text -> text);
	}
}
