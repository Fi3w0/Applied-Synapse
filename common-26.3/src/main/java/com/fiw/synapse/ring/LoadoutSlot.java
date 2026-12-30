package com.fiw.synapse.ring;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStackTemplate;

/** What a ring's saved hotbar has in one slot. */
public record LoadoutSlot(int slot, ItemStackTemplate item) {
	public static final int MAX = Inventory.SELECTION_SIZE;
	public static final Codec<LoadoutSlot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.intRange(0, MAX - 1).fieldOf("slot").forGetter(LoadoutSlot::slot),
			ItemStackTemplate.CODEC.fieldOf("item").forGetter(LoadoutSlot::item))
			.apply(instance, LoadoutSlot::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, LoadoutSlot> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, LoadoutSlot::slot,
			ItemStackTemplate.STREAM_CODEC, LoadoutSlot::item,
			LoadoutSlot::new);
}
