package com.fiw.synapse.neoforge.client.integration;

import java.lang.reflect.Method;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mojang.blaze3d.pipeline.RenderPipeline;

import appeng.client.render.AERenderPipelines;

/**
 * Registers the through-wall line pipeline with Iris when Iris is loaded, so active shader
 * packs draw through-wall outlines and beacons instead of skipping them.
 */
public final class IrisCompat {
	private static final Logger LOGGER = LoggerFactory.getLogger(IrisCompat.class);

	private IrisCompat() {
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void register() {
		try {
			Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Class<? extends Enum> programClass = Class.forName("net.irisshaders.iris.api.v0.IrisProgram")
					.asSubclass(Enum.class);
			Object api = apiClass.getMethod("getInstance").invoke(null);
			Method assign = apiClass.getMethod("assignPipeline", RenderPipeline.class, programClass);
			Object lines = Enum.valueOf(programClass, "LINES");
			assign.invoke(api, AERenderPipelines.LINES_BEHIND_BLOCK.apply(null), lines);
		} catch (ReflectiveOperationException | RuntimeException e) {
			LOGGER.warn("Could not register Applied Synapse pipelines with Iris", e);
		}
	}
}
