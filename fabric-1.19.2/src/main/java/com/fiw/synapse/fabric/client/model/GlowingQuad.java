package com.fiw.synapse.fabric.client.model;

import java.util.List;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** A face with light of its own, kept in its vertices. Terrain reads it from there; items and block entities ask here. */
public final class GlowingQuad extends BakedQuad {
	private static final int LIGHT = 6;

	private final int light;

	private GlowingQuad(int[] vertices, int tint, Direction side, TextureAtlasSprite sprite, boolean shade, int light) {
		super(vertices, tint, side, sprite, shade);
		this.light = light;
	}

	public static BakedQuad of(BakedQuad quad, int light) {
		int[] vertices = quad.getVertices().clone();
		for (int i = LIGHT; i < vertices.length; i += vertices.length / 4) {
			vertices[i] = light;
		}
		return new GlowingQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), light);
	}

	/** The same face with its corners elsewhere, still as bright. */
	static BakedQuad moved(BakedQuad quad, int[] vertices) {
		return moved(quad, vertices, quad.getDirection());
	}

	static BakedQuad moved(BakedQuad quad, int[] vertices, Direction side) {
		return quad instanceof GlowingQuad glowing
				? new GlowingQuad(vertices, quad.getTintIndex(), side, quad.getSprite(), quad.isShade(), glowing.light)
				: new BakedQuad(vertices, quad.getTintIndex(), side, quad.getSprite(), quad.isShade());
	}

	public static boolean anyIn(List<BakedQuad> quads) {
		for (int i = 0; i < quads.size(); i++) {
			if (quads.get(i) instanceof GlowingQuad) {
				return true;
			}
		}
		return false;
	}

	/** The brighter one of the light around and the face's own. */
	public static int brightest(BakedQuad quad, int around) {
		if (!(quad instanceof GlowingQuad glowing)) {
			return around;
		}
		return Math.max(around & 0xFFFF, glowing.light & 0xFFFF) | Math.max(around >>> 16, glowing.light >>> 16) << 16;
	}
}
