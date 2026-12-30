package com.fiw.synapse.client.holo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import it.unimi.dsi.fastutil.objects.Object2ObjectSortedMaps;

import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

import appeng.api.stacks.AEItemKey;

/**
 * Captures an {@link ItemStackRenderState} once through Minecraft's own {@link ItemFeatureRenderer}
 * into a cached {@link HoloItemMesh}. Animated, enchanted or special-rendered items return
 * {@link HoloItemMesh#FALLBACK}.
 */
final class HoloItemBaker {
	private static final int MAX_CACHE = 256;

	private final Map<AEItemKey, HoloItemMesh> entries = new HashMap<>();
	private final ItemFeatureRenderer itemRenderer = new ItemFeatureRenderer();
	private final OutlineBufferSource dummyOutline = new OutlineBufferSource();
	private final SubmitNodeStorage storage = new SubmitNodeStorage();
	private final PoseStack pose = new PoseStack();
	private final CaptureCollector collector = new CaptureCollector(storage);
	private final CaptureBuffers buffers = new CaptureBuffers();
	private Language language;

	HoloItemMesh get(AEItemKey key, ItemStackRenderState state) {
		Language now = Language.getInstance();
		if (language != now || entries.size() >= MAX_CACHE) {
			language = now;
			entries.clear();
		}
		HoloItemMesh cached = entries.get(key);
		if (cached != null) {
			return cached;
		}
		HoloItemMesh baked = bake(state);
		entries.put(key, baked);
		return baked;
	}

	private HoloItemMesh bake(ItemStackRenderState state) {
		if (state.isEmpty() || state.isAnimated()) {
			return HoloItemMesh.FALLBACK;
		}
		storage.clear();
		collector.fallback = false;
		pose.pushPose();
		pose.last().normal().rotateX(-HoloGeometry.TAU / 8);
		state.submit(pose, collector, HoloDraw.LIGHT, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		if (collector.fallback) {
			storage.clear();
			return HoloItemMesh.FALLBACK;
		}
		var collection = storage.order(0);
		if (collection.getItemSubmits().isEmpty()) {
			storage.clear();
			return HoloItemMesh.FALLBACK;
		}
		buffers.clear();
		itemRenderer.renderSolid(collection, buffers, dummyOutline);
		itemRenderer.renderTranslucent(collection, buffers, dummyOutline);
		storage.clear();
		if (buffers.sections.isEmpty()) {
			return HoloItemMesh.FALLBACK;
		}
		HoloItemMesh.Section[] built = new HoloItemMesh.Section[buffers.sections.size()];
		int idx = 0;
		for (var entry : buffers.sections.entrySet()) {
			built[idx++] = entry.getValue().build(entry.getKey());
		}
		buffers.clear();
		return new HoloItemMesh(built, false);
	}

	/** Accepts only plain un-enchanted item submits on order 0; anything else marks fallback. */
	private static final class CaptureCollector implements SubmitNodeCollector {
		private final SubmitNodeStorage storage;
		boolean fallback;

		CaptureCollector(SubmitNodeStorage storage) {
			this.storage = storage;
		}

		@Override
		public OrderedSubmitNodeCollector order(int order) {
			if (order != 0) {
				fallback = true;
			}
			return this;
		}

		@Override
		public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords,
				int overlayCoords, int outlineColor, int[] tintLayers, List<BakedQuad> quads,
				ItemStackRenderState.FoilType foilType) {
			if (foilType != ItemStackRenderState.FoilType.NONE || outlineColor != 0) {
				fallback = true;
				return;
			}
			storage.submitItem(poseStack, displayContext, lightCoords, overlayCoords, outlineColor,
					tintLayers, quads, foilType);
		}

		@Override
		public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
			fallback = true;
		}

		@Override
		public void submitNameTag(PoseStack poseStack, @Nullable Vec3 attachment, int offset, Component name,
				boolean seeThrough, int lightCoords, double distanceSq, CameraRenderState camera) {
			fallback = true;
		}

		@Override
		public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string,
				boolean dropShadow, Font.DisplayMode displayMode, int lightCoords, int color,
				int backgroundColor, int outlineColor) {
			fallback = true;
		}

		@Override
		public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {
			fallback = true;
		}

		@Override
		public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {
			fallback = true;
		}

		@Override
		public <S> void submitModel(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType,
				int lightCoords, int overlayCoords, int tintedColor, @Nullable TextureAtlasSprite sprite,
				int outlineColor, ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
			fallback = true;
		}

		@Override
		public void submitModelPart(ModelPart modelPart, PoseStack poseStack, RenderType renderType,
				int lightCoords, int overlayCoords, @Nullable TextureAtlasSprite sprite, boolean sheeted,
				boolean hasFoil, int tintedColor, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling,
				int outlineColor) {
			fallback = true;
		}

		@Override
		public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState state) {
			fallback = true;
		}

		@Override
		public void submitBlockModel(PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts,
				int[] tintLayers, int lightCoords, int overlayCoords, int outlineColor) {
			fallback = true;
		}

		@Override
		public void submitBreakingBlockModel(PoseStack poseStack, BlockStateModel model, long seed, int progress) {
			fallback = true;
		}

		@Override
		public void submitCustomGeometry(PoseStack poseStack, RenderType renderType,
				SubmitNodeCollector.CustomGeometryRenderer customGeometryRenderer) {
			fallback = true;
		}

		@Override
		public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer particleGroupRenderer) {
			fallback = true;
		}
	}

	private static final class CaptureBuffers extends MultiBufferSource.BufferSource {
		final Map<RenderType, HoloItemMesh.SectionBuilder> sections = new LinkedHashMap<>();

		CaptureBuffers() {
			super(new ByteBufferBuilder(16), Object2ObjectSortedMaps.emptyMap());
		}

		void clear() {
			sections.clear();
		}

		@Override
		public VertexConsumer getBuffer(RenderType renderType) {
			return sections.computeIfAbsent(renderType, k -> new HoloItemMesh.SectionBuilder());
		}
	}
}
