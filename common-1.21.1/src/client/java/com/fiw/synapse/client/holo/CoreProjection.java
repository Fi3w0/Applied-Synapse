package com.fiw.synapse.client.holo;

import static com.fiw.synapse.client.holo.HoloDraw.*;

import com.mojang.blaze3d.vertex.PoseStack;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Violet fluix crystal inside a tilted orbit. The lettering follows the outer dial. */
final class CoreProjection {
	private static final float Y = HoloGeometry.CORE_Y;
	private static final int[] CRYSTAL_FACES = {
			alpha(0x883bff, 32),
			alpha(0x883bff, 42),
			alpha(0x883bff, 52),
			alpha(0x883bff, 62),
			alpha(0x883bff, 72)
	};

	final HoloItemBaker items = new HoloItemBaker();
	private final float[] unitX = new float[HoloGeometry.PENTAGON];
	private final float[] unitZ = new float[HoloGeometry.PENTAGON];
	private HoloArcMesh title;
	private HoloArcMesh locked;
	private final Reference2ObjectOpenHashMap<FormattedCharSequence, HoloArcMesh> counts =
			new Reference2ObjectOpenHashMap<>();
	private final Reference2ObjectOpenHashMap<FormattedCharSequence, HoloArcMesh> lockedCounts =
			new Reference2ObjectOpenHashMap<>();

	void crystal(HoloDraw d) {
		float angle = d.time * .045f;
		float cosA = Mth.cos(angle);
		float sinA = Mth.sin(angle);
		for (int i = 0; i < HoloGeometry.PENTAGON; i++) {
			float cx = HoloGeometry.PENT_COS[i];
			float cz = HoloGeometry.PENT_SIN[i];
			unitX[i] = cx * cosA - cz * sinA;
			unitZ[i] = cx * sinA + cz * cosA;
		}
		crystalShell(d, .15f, .195f, 0xffc699ff);
		if (!d.far) {
			crystalShell(d, .072f, .112f, 0xfff7dcff);
		}
	}

	private void crystalShell(HoloDraw d, float r, float h, int color) {
		float top = Y + h;
		float bottom = Y - h;
		for (int i = 0; i < HoloGeometry.PENTAGON; i++) {
			int next = i == HoloGeometry.PENTAGON - 1 ? 0 : i + 1;
			float x = r * unitX[i], z = r * unitZ[i];
			float u = r * unitX[next], v = r * unitZ[next];
			int face = CRYSTAL_FACES[i];
			d.point(0, top, 0, face);
			d.point(x, Y, z, face);
			d.point(0, bottom, 0, face);
			d.point(u, Y, v, face);
			d.line(x, Y, z, u, Y, v, .004f, color);
			d.line(x, Y, z, 0, top, 0, .004f, color);
			d.line(x, Y, z, 0, bottom, 0, .004f, color);
		}
	}

	void contents(HoloDraw d, HoloRenderState s, PoseStack pose, MultiBufferSource buffers) {
		d.submitItems(pose, buffers);
		Minecraft client = Minecraft.getInstance();
		Language lang = Language.getInstance();
		BakedModel missing = client.getModelManager().getMissingModel();
		// Both settings throw away the glyphs the arcs were made of.
		int glyphs = (client.options.forceUnicodeFont().get() ? 1 : 0)
				| (client.options.japaneseGlyphVariants().get() ? 2 : 0);

		HoloArcMesh header;
		if (d.locked) {
			if (locked == null || !locked.matches(s.header, d.bright, lang, missing, glyphs)) {
				locked = HoloArcMesh.bake(s.header, s.headerWidth, 1, d.bright, lang, missing, glyphs);
			}
			header = locked;
		} else {
			if (title == null || !title.matches(s.header, d.bright, lang, missing, glyphs)) {
				title = HoloArcMesh.bake(s.header, s.headerWidth, 1, d.bright, lang, missing, glyphs);
			}
			header = title;
		}
		PoseStack.Pose last = pose.last();
		header.render(last, buffers);

		int footerColor = d.locked ? d.bright : 0xffffffff;
		var map = d.locked ? lockedCounts : counts;
		HoloArcMesh footer = map.get(s.footer);
		if (footer == null || !footer.matches(s.footer, footerColor, lang, missing, glyphs)) {
			if (map.size() >= 64) {
				map.clear();
			}
			footer = HoloArcMesh.bake(s.footer, s.footerWidth, -1, footerColor, lang, missing, glyphs);
			map.put(s.footer, footer);
		}
		footer.render(last, buffers);
	}
}
