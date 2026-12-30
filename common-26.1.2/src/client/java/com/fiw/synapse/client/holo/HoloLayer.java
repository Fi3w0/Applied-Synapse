package com.fiw.synapse.client.holo;

import com.fiw.synapse.AppliedSynapse;

import com.mojang.blaze3d.pipeline.RenderPipeline;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * How the light of the hologram is drawn: see-through quads with only a colour, seen from both sides. A layer of
 * its own, so that it can be made known to shader mods without a word about what other mods draw.
 */
public final class HoloLayer {
	public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
			.withLocation(AppliedSynapse.id("pipeline/hologram")).withCull(false).build();
	static final RenderType TYPE = RenderType.create("applied_synapse_hologram",
			RenderSetup.builder(PIPELINE).createRenderSetup());

	private HoloLayer() {
	}
}
