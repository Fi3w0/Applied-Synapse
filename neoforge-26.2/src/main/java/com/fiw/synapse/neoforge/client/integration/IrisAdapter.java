package com.fiw.synapse.neoforge.client.integration;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.holo.HoloLayer;

import com.mojang.blaze3d.pipeline.RenderPipeline;

/**
 * Tells Iris how to draw the hologram while a shader pack is on: it leaves out every layer it does not know.
 * Reflection, because this one call is all we need of it. Loaded only when Iris is there.
 */
public final class IrisAdapter {
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void register() {
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Class program = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
			api.getMethod("assignPipeline", RenderPipeline.class, program).invoke(api.getMethod("getInstance").invoke(null),
					HoloLayer.PIPELINE, Enum.valueOf(program, "BASIC"));
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			AppliedSynapse.LOGGER.warn("Iris took no hologram: it is not drawn while a shader pack is on", e);
		}
	}

	private IrisAdapter() {
	}
}
