package com.fiw.synapse.client.holo;

import com.mojang.math.Vector3f;
import com.fiw.synapse.codec.KeyStacks;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import com.fiw.synapse.wrench.WrenchContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.locale.Language;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import appeng.api.stacks.AEItemKey;

/**
 * Captures a static item once through Minecraft's own {@link ItemRenderer} into a cached
 * {@link HoloItemMesh}. Animated, enchanted or custom-rendered items return
 * {@link HoloItemMesh#FALLBACK}.
 */
final class HoloItemBaker {
	private static final int MAX_CACHE = 256;

	private final Map<AEItemKey, HoloItemMesh> entries = new HashMap<>();
	private final PoseStack pose = new PoseStack();
	private final CaptureBuffers buffers = new CaptureBuffers();
	private Language language;
	private BakedModel missingModel;

	HoloItemMesh get(AEItemKey key, Level level, int seed) {
		Language now = Language.getInstance();
		BakedModel nowMissing = Minecraft.getInstance().getModelManager().getMissingModel();
		if (language != now || missingModel != nowMissing || entries.size() >= MAX_CACHE) {
			language = now;
			missingModel = nowMissing;
			entries.clear();
		}
		HoloItemMesh cached = entries.get(key);
		if (cached != null) {
			return cached;
		}
		HoloItemMesh baked = bake(KeyStacks.of(key), level, seed);
		entries.put(key, baked);
		return baked;
	}

	static boolean isAnimated(ItemStack stack) {
		return stack.is(ItemTags.COMPASSES) || stack.is(Items.CLOCK) || stack.is(WrenchContent.wrench.get());
	}

	private HoloItemMesh bake(ItemStack stack, Level level, int seed) {
		if (stack.isEmpty() || stack.hasFoil() || isAnimated(stack)) {
			return HoloItemMesh.FALLBACK;
		}
		ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
		BakedModel model = itemRenderer.getModel(stack, level, null, seed);
		if (model.isCustomRenderer()) {
			return HoloItemMesh.FALLBACK;
		}
		buffers.clear();
		pose.pushPose();
		pose.last().normal().mul(Vector3f.XP.rotation(-HoloGeometry.TAU / 8));
		itemRenderer.render(stack, ItemTransforms.TransformType.GUI, false, pose, buffers,
				HoloDraw.LIGHT, OverlayTexture.NO_OVERLAY, model);
		pose.popPose();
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

	private static final class CaptureBuffers implements MultiBufferSource {
		final Map<RenderType, HoloItemMesh.SectionBuilder> sections = new LinkedHashMap<>();

		void clear() {
			sections.clear();
		}

		@Override
		public VertexConsumer getBuffer(RenderType renderType) {
			return sections.computeIfAbsent(renderType, k -> new HoloItemMesh.SectionBuilder());
		}
	}
}
