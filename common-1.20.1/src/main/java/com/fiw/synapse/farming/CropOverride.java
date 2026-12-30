package com.fiw.synapse.farming;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * A datapack rule for one block or block tag: the block is mature when the property is at least
 * the minimum. With {@code pick} it is right clicked instead of broken. The minimum is at least 1:
 * 0 would call a crop mature the moment it is planted, so such an entry is refused.
 */
public record CropOverride(String property, int min, boolean pick) {
	public static final Codec<CropOverride> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("property").forGetter(CropOverride::property),
			Codec.intRange(1, Integer.MAX_VALUE).fieldOf("min").forGetter(CropOverride::min),
			Codec.BOOL.optionalFieldOf("pick", false).forGetter(CropOverride::pick))
			.apply(instance, CropOverride::new));

	/** Booleans count as 0 and 1. A missing or non-numeric property is never mature. */
	boolean isMature(BlockState state) {
		Property<?> found = find(state.getBlock());
		return found != null && isMatureAt(state.getValue(found));
	}

	/**
	 * Whether a block can ever be mature by this rule: not when it lacks the property, or when the
	 * minimum is above everything the property can hold.
	 */
	public boolean canMature(Block block) {
		Property<?> found = find(block);
		return found != null && found.getPossibleValues().stream().anyMatch(this::isMatureAt);
	}

	@Nullable
	private Property<?> find(Block block) {
		return block.getStateDefinition().getProperty(property);
	}

	private boolean isMatureAt(Object value) {
		return value instanceof Integer number ? number >= min : value instanceof Boolean flag && (flag ? 1 : 0) >= min;
	}
}
