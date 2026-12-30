package com.fiw.synapse.codec;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

import com.mojang.datafixers.util.Function3;
import com.mojang.datafixers.util.Function4;
import com.mojang.datafixers.util.Function5;
import com.mojang.datafixers.util.Function6;

/** Minimal 1.20.1 stream codec over ByteBuf / FriendlyByteBuf, matching 1.21's StreamCodec surface. */
public interface BufCodec<B, T> {
	T decode(B buf);

	void encode(B buf, T value);

	static <B, T> BufCodec<B, T> of(BiConsumer<B, T> encoder, Function<B, T> decoder) {
		return new BufCodec<>() {
			@Override
			public T decode(B buf) {
				return decoder.apply(buf);
			}

			@Override
			public void encode(B buf, T value) {
				encoder.accept(buf, value);
			}
		};
	}

	static <B, T> BufCodec<B, T> ofMember(BiConsumer<T, B> encoder, Function<B, T> decoder) {
		return of((buf, value) -> encoder.accept(value, buf), decoder);
	}

	default <U> BufCodec<B, U> map(Function<? super T, ? extends U> from, Function<? super U, ? extends T> to) {
		return of((buf, value) -> encode(buf, to.apply(value)), buf -> from.apply(decode(buf)));
	}

	/** The same for a buffer that can do more. */
	default <O extends B> BufCodec<O, T> cast() {
		return of(this::encode, this::decode);
	}

	default <R> R apply(Function<BufCodec<B, T>, R> operator) {
		return operator.apply(this);
	}

	static <B, C, T1> BufCodec<B, C> composite(
			BufCodec<? super B, T1> c1, Function<C, T1> g1,
			Function<T1, C> ctor) {
		return of(
				(buf, v) -> c1.encode(buf, g1.apply(v)),
				buf -> ctor.apply(c1.decode(buf)));
	}

	static <B, C, T1, T2> BufCodec<B, C> composite(
			BufCodec<? super B, T1> c1, Function<C, T1> g1,
			BufCodec<? super B, T2> c2, Function<C, T2> g2,
			BiFunction<T1, T2, C> ctor) {
		return of(
				(buf, v) -> {
					c1.encode(buf, g1.apply(v));
					c2.encode(buf, g2.apply(v));
				},
				buf -> ctor.apply(c1.decode(buf), c2.decode(buf)));
	}

	static <B, C, T1, T2, T3> BufCodec<B, C> composite(
			BufCodec<? super B, T1> c1, Function<C, T1> g1,
			BufCodec<? super B, T2> c2, Function<C, T2> g2,
			BufCodec<? super B, T3> c3, Function<C, T3> g3,
			Function3<T1, T2, T3, C> ctor) {
		return of(
				(buf, v) -> {
					c1.encode(buf, g1.apply(v));
					c2.encode(buf, g2.apply(v));
					c3.encode(buf, g3.apply(v));
				},
				buf -> ctor.apply(c1.decode(buf), c2.decode(buf), c3.decode(buf)));
	}

	static <B, C, T1, T2, T3, T4> BufCodec<B, C> composite(
			BufCodec<? super B, T1> c1, Function<C, T1> g1,
			BufCodec<? super B, T2> c2, Function<C, T2> g2,
			BufCodec<? super B, T3> c3, Function<C, T3> g3,
			BufCodec<? super B, T4> c4, Function<C, T4> g4,
			Function4<T1, T2, T3, T4, C> ctor) {
		return of(
				(buf, v) -> {
					c1.encode(buf, g1.apply(v));
					c2.encode(buf, g2.apply(v));
					c3.encode(buf, g3.apply(v));
					c4.encode(buf, g4.apply(v));
				},
				buf -> ctor.apply(c1.decode(buf), c2.decode(buf), c3.decode(buf), c4.decode(buf)));
	}

	static <B, C, T1, T2, T3, T4, T5> BufCodec<B, C> composite(
			BufCodec<? super B, T1> c1, Function<C, T1> g1,
			BufCodec<? super B, T2> c2, Function<C, T2> g2,
			BufCodec<? super B, T3> c3, Function<C, T3> g3,
			BufCodec<? super B, T4> c4, Function<C, T4> g4,
			BufCodec<? super B, T5> c5, Function<C, T5> g5,
			Function5<T1, T2, T3, T4, T5, C> ctor) {
		return of(
				(buf, v) -> {
					c1.encode(buf, g1.apply(v));
					c2.encode(buf, g2.apply(v));
					c3.encode(buf, g3.apply(v));
					c4.encode(buf, g4.apply(v));
					c5.encode(buf, g5.apply(v));
				},
				buf -> ctor.apply(c1.decode(buf), c2.decode(buf), c3.decode(buf), c4.decode(buf), c5.decode(buf)));
	}

	static <B, C, T1, T2, T3, T4, T5, T6> BufCodec<B, C> composite(
			BufCodec<? super B, T1> c1, Function<C, T1> g1,
			BufCodec<? super B, T2> c2, Function<C, T2> g2,
			BufCodec<? super B, T3> c3, Function<C, T3> g3,
			BufCodec<? super B, T4> c4, Function<C, T4> g4,
			BufCodec<? super B, T5> c5, Function<C, T5> g5,
			BufCodec<? super B, T6> c6, Function<C, T6> g6,
			Function6<T1, T2, T3, T4, T5, T6, C> ctor) {
		return of(
				(buf, v) -> {
					c1.encode(buf, g1.apply(v));
					c2.encode(buf, g2.apply(v));
					c3.encode(buf, g3.apply(v));
					c4.encode(buf, g4.apply(v));
					c5.encode(buf, g5.apply(v));
					c6.encode(buf, g6.apply(v));
				},
				buf -> ctor.apply(c1.decode(buf), c2.decode(buf), c3.decode(buf), c4.decode(buf), c5.decode(buf),
						c6.decode(buf)));
	}
}
