package com.fiw.synapse.client.item;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** An item model that turns round an axis along z, for a gear on an item. Used in item files as {@code applied_synapse:spinning}. */
public final class SpinningItemModel implements ItemModel {
	private final Unbaked settings;
	private final Matrix4fc base;
	/** The wrapped model copies this into the frame each time it is drawn. */
	private final Matrix4f turned = new Matrix4f();
	private final ItemModel model;

	private SpinningItemModel(Unbaked settings, BakingContext context, Matrix4fc base) {
		this.settings = settings;
		this.base = base;
		this.model = new CuboidItemModelWrapper.Unbaked(settings.model, Optional.empty(), List.of()).bake(context, turned);
	}

	@Override
	public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext display,
			@Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
		long period = Math.max(1, (long) (settings.seconds * 1000));
		float angle = (float) (2 * Math.PI * (Util.getMillis() % period) / period);
		float x = settings.x / 16;
		float y = settings.y / 16;
		turned.set(base).translate(x, y, 0).rotateZ(angle).translate(-x, -y, 0);
		output.setAnimated();
		model.update(output, item, resolver, display, level, owner, seed);
	}

	/** The axis in model units and the seconds one full turn takes. */
	public record Unbaked(Identifier model, float x, float y, float seconds) implements ItemModel.Unbaked {
		public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				Identifier.CODEC.fieldOf("model").forGetter(Unbaked::model),
				Codec.FLOAT.fieldOf("x").forGetter(Unbaked::x),
				Codec.FLOAT.fieldOf("y").forGetter(Unbaked::y),
				Codec.FLOAT.fieldOf("seconds").forGetter(Unbaked::seconds)).apply(instance, Unbaked::new));

		@Override
		public void resolveDependencies(Resolver resolver) {
			resolver.markDependency(model);
		}

		@Override
		public ItemModel bake(BakingContext context, Matrix4fc transformation) {
			return new SpinningItemModel(this, context, transformation);
		}

		@Override
		public MapCodec<Unbaked> type() {
			return CODEC;
		}
	}
}
