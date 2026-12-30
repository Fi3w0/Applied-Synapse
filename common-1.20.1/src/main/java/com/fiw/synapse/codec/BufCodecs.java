package com.fiw.synapse.codec;

import net.minecraft.core.Registry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/** Standard 1.20.1 buffer codecs matching 1.21's ByteBufCodecs. */
public final class BufCodecs {
	public static final BufCodec<ByteBuf, Boolean> BOOL = BufCodec.of(ByteBuf::writeBoolean, ByteBuf::readBoolean);
	public static final BufCodec<ByteBuf, Integer> INT = BufCodec.of(ByteBuf::writeInt, ByteBuf::readInt);
	public static final BufCodec<ByteBuf, Long> LONG = BufCodec.of(ByteBuf::writeLong, ByteBuf::readLong);
	public static final BufCodec<ByteBuf, Float> FLOAT = BufCodec.of(ByteBuf::writeFloat, ByteBuf::readFloat);
	public static final BufCodec<ByteBuf, Double> DOUBLE = BufCodec.of(ByteBuf::writeDouble, ByteBuf::readDouble);
	public static final BufCodec<ByteBuf, Integer> VAR_INT = BufCodec.of(BufCodecs::writeVarInt, BufCodecs::readVarInt);
	public static final BufCodec<ByteBuf, Long> VAR_LONG = BufCodec.of(BufCodecs::writeVarLong, BufCodecs::readVarLong);
	public static final BufCodec<ByteBuf, String> STRING_UTF8 = stringUtf8(32767);
	public static final BufCodec<ByteBuf, Short> SHORT = BufCodec.of((buf, value) -> buf.writeShort(value), ByteBuf::readShort);
	public static final BufCodec<FriendlyByteBuf, BlockPos> BLOCK_POS = BufCodec.of(FriendlyByteBuf::writeBlockPos, FriendlyByteBuf::readBlockPos);
	public static final BufCodec<FriendlyByteBuf, Direction> DIRECTION = BufCodec.of(FriendlyByteBuf::writeEnum, buf -> buf.readEnum(Direction.class));
	public static final BufCodec<FriendlyByteBuf, UUID> UUID = BufCodec.of(FriendlyByteBuf::writeUUID, FriendlyByteBuf::readUUID);
	public static final BufCodec<FriendlyByteBuf, ResourceLocation> RESOURCE_LOCATION = BufCodec.of(
			FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::readResourceLocation);
	public static final BufCodec<FriendlyByteBuf, ResourceKey<Level>> DIMENSION = BufCodec.of(
			(buf, key) -> buf.writeResourceKey(key),
			buf -> buf.readResourceKey(Registries.DIMENSION));
	public static final BufCodec<FriendlyByteBuf, GlobalPos> GLOBAL_POS = BufCodec.of(
			FriendlyByteBuf::writeGlobalPos, FriendlyByteBuf::readGlobalPos);
	public static final BufCodec<FriendlyByteBuf, Component> COMPONENT = BufCodec.of(
			FriendlyByteBuf::writeComponent, FriendlyByteBuf::readComponent);
	public static final BufCodec<FriendlyByteBuf, AEKey> AE_KEY = BufCodec.of(AEKey::writeKey, AEKey::readKey);
	public static final BufCodec<FriendlyByteBuf, AEKey> OPTIONAL_AE_KEY = BufCodec.of(
			AEKey::writeOptionalKey, AEKey::readOptionalKey);
	public static final BufCodec<FriendlyByteBuf, GenericStack> GENERIC_STACK = BufCodec.of(
			(buf, stack) -> GenericStack.writeBuffer(stack, buf), GenericStack::readBuffer);

	private BufCodecs() {
	}

	public static BufCodec<ByteBuf, String> stringUtf8(int max) {
		return BufCodec.of(
				(buf, value) -> new FriendlyByteBuf(buf).writeUtf(value, max),
				buf -> new FriendlyByteBuf(buf).readUtf(max));
	}

	/** What is registered, sent by its number, which Forge and Fabric keep the same on both sides. */
	public static <T> BufCodec<FriendlyByteBuf, T> registry(Registry<T> registry) {
		return BufCodec.of((buf, value) -> buf.writeId(registry, value), buf -> {
			T value = buf.readById(registry);
			if (value == null) {
				throw new DecoderException("Unknown number for " + registry.key().location());
			}
			return value;
		});
	}

	public static <T> BufCodec<ByteBuf, T> idMapper(IntFunction<T> byId, ToIntFunction<T> toId) {
		return VAR_INT.map(byId::apply, toId::applyAsInt);
	}

	public static <B extends ByteBuf, T> Function<BufCodec<B, T>, BufCodec<B, List<T>>> list() {
		return list(Integer.MAX_VALUE);
	}

	public static <B extends ByteBuf, T> Function<BufCodec<B, T>, BufCodec<B, List<T>>> list(int max) {
		return element -> BufCodec.of(
				(buf, values) -> {
					writeVarInt(buf, values.size());
					for (T value : values) {
						element.encode(buf, value);
					}
				},
				buf -> {
					int size = readVarInt(buf);
					if (size < 0 || size > max) {
						throw new DecoderException("List size " + size + " exceeds max " + max);
					}
					List<T> out = new ArrayList<>(Math.min(size, 64));
					for (int i = 0; i < size; i++) {
						out.add(element.decode(buf));
					}
					return out;
				});
	}

	public static <B extends ByteBuf, T> BufCodec<B, Optional<T>> optional(BufCodec<B, T> element) {
		return BufCodec.of(
				(buf, value) -> {
					buf.writeBoolean(value.isPresent());
					value.ifPresent(v -> element.encode(buf, v));
				},
				buf -> buf.readBoolean() ? Optional.of(element.decode(buf)) : Optional.empty());
	}

	public static <T> BufCodec<FriendlyByteBuf, T> fromCodecWithRegistries(com.mojang.serialization.Codec<T> codec) {
		return BufCodec.of(
				(buf, value) -> {
					net.minecraft.nbt.CompoundTag wrap = new net.minecraft.nbt.CompoundTag();
					com.fiw.synapse.SavedTags.write(wrap, "v", codec, value);
					buf.writeNbt(wrap);
				},
				buf -> {
					net.minecraft.nbt.CompoundTag wrap = buf.readNbt();
					if (wrap == null) {
						throw new DecoderException("Missing NBT payload");
					}
					return com.fiw.synapse.SavedTags.read(wrap, "v", codec)
							.orElseThrow(() -> new DecoderException("Unreadable NBT payload"));
				});
	}

	private static void writeVarInt(ByteBuf buf, int value) {
		while ((value & -128) != 0) {
			buf.writeByte(value & 127 | 128);
			value >>>= 7;
		}
		buf.writeByte(value);
	}

	private static int readVarInt(ByteBuf buf) {
		int i = 0;
		int j = 0;
		byte b;
		do {
			b = buf.readByte();
			i |= (b & 127) << j++ * 7;
			if (j > 5) {
				throw new DecoderException("VarInt too big");
			}
		} while ((b & 128) == 128);
		return i;
	}

	private static void writeVarLong(ByteBuf buf, long value) {
		while ((value & -128L) != 0L) {
			buf.writeByte((int) (value & 127L) | 128);
			value >>>= 7;
		}
		buf.writeByte((int) value);
	}

	private static long readVarLong(ByteBuf buf) {
		long i = 0L;
		int j = 0;
		byte b;
		do {
			b = buf.readByte();
			i |= (long) (b & 127) << j++ * 7;
			if (j > 10) {
				throw new DecoderException("VarLong too big");
			}
		} while ((b & 128) == 128);
		return i;
	}
}
