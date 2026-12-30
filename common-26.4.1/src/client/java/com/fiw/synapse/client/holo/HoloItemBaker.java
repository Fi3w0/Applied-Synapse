package com.fiw.synapse.client.holo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;

import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import appeng.api.stacks.AEItemKey;

/**
 * Captures an {@link ItemStackRenderState} once into a cached {@link HoloItemMesh}, quad for quad as
 * Minecraft's own ItemFeatureRenderer writes them. Animated, enchanted or special-rendered items return
 * {@link HoloItemMesh#FALLBACK}.
 */
final class HoloItemBaker {
	private static final int MAX_CACHE = 256;

	private final Map<AEItemKey, HoloItemMesh> entries = new HashMap<>();
	private final PoseStack pose = new PoseStack();
	private final CaptureCollector collector = new CaptureCollector();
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
		collector.fallback = false;
		collector.sections.clear();
		pose.pushPose();
		pose.last().normal().rotateX(-HoloGeometry.TAU / 8);
		state.submit(pose, collector, HoloDraw.LIGHT, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		if (collector.fallback || collector.sections.isEmpty()) {
			collector.sections.clear();
			return HoloItemMesh.FALLBACK;
		}
		HoloItemMesh.Section[] built = new HoloItemMesh.Section[collector.sections.size()];
		int idx = 0;
		for (var entry : collector.sections.entrySet()) {
			built[idx++] = entry.getValue().build(entry.getKey());
		}
		collector.sections.clear();
		return new HoloItemMesh(built, false);
	}

	/** Accepts only plain un-enchanted items on order 0; anything else marks fallback. */
	private static final class CaptureCollector implements SubmitNodeCollector {
		final Map<RenderType, HoloItemMesh.SectionBuilder> sections = new LinkedHashMap<>();
		private final QuadInstance instance = new QuadInstance();
		boolean fallback;

		@Override
		public OrderedSubmitNodeCollector order(int order) {
			if (order != 0) {
				fallback = true;
			}
			return this;
		}

		@Override
		public void submitShadow(PoseStack arg0, float arg1, List<EntityRenderState.ShadowPiece> arg2) {
			fallback = true;
		}

		@Override
		public void submitNameTag(PoseStack arg0, Vec3 arg1, int arg2, Component arg3, boolean arg4, int arg5,
				CameraRenderState arg6) {
			fallback = true;
		}

		@Override
		public void submitText(PoseStack arg0, float arg1, float arg2, FormattedCharSequence arg3, boolean arg4,
				Font.DisplayMode arg5, int arg6, int arg7, int arg8, int arg9) {
			fallback = true;
		}

		@Override
		public void submitTextBackground(PoseStack arg0, float arg1, float arg2, float arg3, float arg4, int arg5,
				Font.DisplayMode arg6, int arg7) {
			fallback = true;
		}

		@Override
		public void submitFlame(PoseStack arg0, EntityRenderState arg1, Quaternionf arg2) {
			fallback = true;
		}

		@Override
		public void submitLeash(PoseStack arg0, EntityRenderState.LeashState arg1) {
			fallback = true;
		}

		@Override
		public <S> void submitModel(Model<? super S> arg0, S arg1, PoseStack arg2, RenderType arg3, int arg4,
				int arg5, int arg6, UvMapping arg7, int arg8) {
			fallback = true;
		}

		@Override
		public <S> void submitCrumblingOverlay(Model<? super S> arg0, S arg1, PoseStack arg2, RenderType arg3,
				int arg4, int arg5, int arg6, ModelFeatureRenderer.CrumblingOverlay arg7) {
			fallback = true;
		}

		@Override
		public void submitMovingBlock(PoseStack arg0, MovingBlockRenderState arg1, int arg2) {
			fallback = true;
		}

		@Override
		public void submitBlockModel(PoseStack arg0, RenderType arg1, List<BlockStateModelPart> arg2, int[] arg3,
				int arg4, int arg5, int arg6) {
			fallback = true;
		}

		@Override
		public void submitBreakingBlockModel(PoseStack arg0, List<BlockStateModelPart> arg1, int arg2, boolean arg3) {
			fallback = true;
		}

		@Override
		public void submitShapeOutline(PoseStack arg0, VoxelShape arg1, RenderType arg2, int arg3, float arg4,
				boolean arg5) {
			fallback = true;
		}

		@Override
		public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline,
				int[] tints, ItemQuads quads, ItemStackRenderState.FoilType foil) {
			if (foil != ItemStackRenderState.FoilType.NONE || outline != 0) {
				fallback = true;
				return;
			}
			instance.setLightCoords(light);
			instance.setOverlayCoords(overlay);
			for (BakedQuad quad : quads.all()) {
				var material = quad.materialInfo();
				int tint = material.isTinted() ? material.tintIndex() : -1;
				instance.setColor(tint >= 0 && tint < tints.length ? tints[tint] : -1);
				sections.computeIfAbsent(material.itemRenderType(), type -> new HoloItemMesh.SectionBuilder())
						.putBakedQuad(pose.last(), quad, instance);
			}
		}

		@Override
		public void submitCustomGeometry(PoseStack arg0, RenderType arg1,
				SubmitNodeCollector.CustomGeometryRenderer arg2) {
			fallback = true;
		}

		@Override
		public void submitQuadParticleGroup(QuadParticleRenderState arg0) {
			fallback = true;
		}

		@Override
		public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group arg0, CameraRenderState arg1, boolean arg2) {
			fallback = true;
		}
	}
}
