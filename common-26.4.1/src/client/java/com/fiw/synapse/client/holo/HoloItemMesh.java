package com.fiw.synapse.client.holo;

import java.util.Arrays;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Baked local-space quads for one static orbiting item. Replaying the primitive arrays directly
 * avoids per-frame {@code ItemSubmit} and {@code putBakedQuad} allocations.
 */
final class HoloItemMesh {
	static final HoloItemMesh FALLBACK = new HoloItemMesh(new Section[0], true);

	final Section[] sections;
	final boolean fallback;

	HoloItemMesh(Section[] sections, boolean fallback) {
		this.sections = sections;
		this.fallback = fallback;
	}

	record Section(RenderType renderType, int quadCount, int faceQuadCount, boolean uniformNormals,
			float[] pos, float[] uv, int[] color, int[] light, float[] normal) {
		void emit(PoseStack.Pose pose, Matrix4f m, float ox, float oy, float oz, float scale,
				boolean flatEdges, VertexConsumer vc, Vector3f tmp) {
			float sm00 = m.m00() * scale, sm01 = m.m01() * scale, sm02 = m.m02() * scale;
			float sm10 = m.m10() * scale, sm11 = m.m11() * scale, sm12 = m.m12() * scale;
			float sm20 = m.m20() * scale, sm21 = m.m21() * scale, sm22 = m.m22() * scale;
			float tx0 = m.m00() * ox + m.m10() * oy + m.m20() * oz + m.m30();
			float ty0 = m.m01() * ox + m.m11() * oy + m.m21() * oz + m.m31();
			float tz0 = m.m02() * ox + m.m12() * oy + m.m22() * oz + m.m32();
			int count = flatEdges ? quadCount : faceQuadCount;
			float lastNx = Float.NaN, lastNy = Float.NaN, lastNz = Float.NaN;
			float tnx = 0, tny = 0, tnz = 0;
			if (uniformNormals) {
				for (int q = 0; q < count; q++) {
					int nBase = q * 3;
					float nx = normal[nBase], ny = normal[nBase + 1], nz = normal[nBase + 2];
					if (nx != lastNx || ny != lastNy || nz != lastNz) {
						pose.transformNormal(nx, ny, nz, tmp);
						tnx = tmp.x;
						tny = tmp.y;
						tnz = tmp.z;
						lastNx = nx;
						lastNy = ny;
						lastNz = nz;
					}
					int vBase = q * 4;
					int pBase = vBase * 3;
					int tBase = vBase * 2;
					for (int k = 0; k < 4; k++) {
						int v = vBase + k;
						int p = pBase + k * 3;
						int t = tBase + k * 2;
						float x = pos[p], y = pos[p + 1], z = pos[p + 2];
						vc.addVertex(
								sm00 * x + sm10 * y + sm20 * z + tx0,
								sm01 * x + sm11 * y + sm21 * z + ty0,
								sm02 * x + sm12 * y + sm22 * z + tz0,
								color[v], uv[t], uv[t + 1],
								OverlayTexture.NO_OVERLAY, light[v],
								tnx, tny, tnz);
					}
				}
				return;
			}
			for (int q = 0; q < count; q++) {
				int vBase = q * 4;
				int pBase = vBase * 3;
				int tBase = vBase * 2;
				for (int k = 0; k < 4; k++) {
					int v = vBase + k;
					int p = pBase + k * 3;
					int t = tBase + k * 2;
					float nx = normal[p], ny = normal[p + 1], nz = normal[p + 2];
					if (nx != lastNx || ny != lastNy || nz != lastNz) {
						pose.transformNormal(nx, ny, nz, tmp);
						tnx = tmp.x;
						tny = tmp.y;
						tnz = tmp.z;
						lastNx = nx;
						lastNy = ny;
						lastNz = nz;
					}
					float x = pos[p], y = pos[p + 1], z = pos[p + 2];
					vc.addVertex(
							sm00 * x + sm10 * y + sm20 * z + tx0,
							sm01 * x + sm11 * y + sm21 * z + ty0,
							sm02 * x + sm12 * y + sm22 * z + tz0,
							color[v], uv[t], uv[t + 1],
							OverlayTexture.NO_OVERLAY, light[v],
							tnx, tny, tnz);
				}
			}
		}
	}

	static final class SectionBuilder implements VertexConsumer {
		private float[] pos = new float[192];
		private float[] uv = new float[128];
		private int[] color = new int[64];
		private int[] light = new int[64];
		private float[] normal = new float[192];
		private int count;

		private void ensure(int need) {
			if (need <= color.length) {
				return;
			}
			int cap = Math.max(color.length * 2, need);
			pos = Arrays.copyOf(pos, cap * 3);
			uv = Arrays.copyOf(uv, cap * 2);
			color = Arrays.copyOf(color, cap);
			light = Arrays.copyOf(light, cap);
			normal = Arrays.copyOf(normal, cap * 3);
		}

		@Override
		public void addVertex(float x, float y, float z, int argb, float u, float v,
				int overlayCoords, int lightCoords, float nx, float ny, float nz) {
			ensure(count + 1);
			int p = count * 3;
			int t = count * 2;
			pos[p] = x;
			pos[p + 1] = y;
			pos[p + 2] = z;
			color[count] = argb;
			uv[t] = u;
			uv[t + 1] = v;
			light[count] = lightCoords;
			normal[p] = nx;
			normal[p + 1] = ny;
			normal[p + 2] = nz;
			count++;
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			ensure(count + 1);
			int p = count * 3;
			pos[p] = x;
			pos[p + 1] = y;
			pos[p + 2] = z;
			color[count] = -1;
			light[count] = HoloDraw.LIGHT;
			count++;
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			color[count - 1] = (a & 0xff) << 24 | (r & 0xff) << 16 | (g & 0xff) << 8 | (b & 0xff);
			return this;
		}

		@Override
		public VertexConsumer setColor(int argb) {
			color[count - 1] = argb;
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			int t = (count - 1) * 2;
			uv[t] = u;
			uv[t + 1] = v;
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		/** Only the enchantment glint uses these, and enchanted items are never baked. */
		@Override
		public VertexConsumer setUv3(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			light[count - 1] = (u & 0xffff) | ((v & 0xffff) << 16);
			return this;
		}

		@Override
		public VertexConsumer setLight(int packedLightCoords) {
			light[count - 1] = packedLightCoords;
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			int p = (count - 1) * 3;
			normal[p] = x;
			normal[p + 1] = y;
			normal[p + 2] = z;
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			return this;
		}

		Section build(RenderType renderType) {
			int quads = count / 4;
			boolean uniform = true;
			for (int q = 0; q < quads && uniform; q++) {
				int b = q * 12;
				float nx = normal[b], ny = normal[b + 1], nz = normal[b + 2];
				for (int k = 1; k < 4; k++) {
					int p = b + k * 3;
					if (normal[p] != nx || normal[p + 1] != ny || normal[p + 2] != nz) {
						uniform = false;
						break;
					}
				}
			}

			// Flat generated sprites (1/16 block thick) have dozens of sub-pixel side strips.
			// Place their front/back faces first, and group side strips by normal to cut normal transforms.
			float minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
			for (int i = 0; i < quads * 4; i++) {
				float z = pos[i * 3 + 2];
				if (z < minZ) {
					minZ = z;
				}
				if (z > maxZ) {
					maxZ = z;
				}
			}
			boolean flatSprite = quads > 8 && (maxZ - minZ) <= 0.08f;
			int[] order = new int[quads];
			for (int q = 0; q < quads; q++) {
				order[q] = q;
			}
			int faceCount = quads;
			if (flatSprite) {
				int faces = 0;
				boolean[] isFace = new boolean[quads];
				for (int q = 0; q < quads; q++) {
					int b = q * 12;
					float z0 = pos[b + 2], z1 = pos[b + 5], z2 = pos[b + 8], z3 = pos[b + 11];
					float qMin = Math.min(Math.min(z0, z1), Math.min(z2, z3));
					float qMax = Math.max(Math.max(z0, z1), Math.max(z2, z3));
					if (qMax - qMin < 0.005f) {
						isFace[q] = true;
						faces++;
					}
				}
				if (faces > 0 && faces < quads) {
					faceCount = faces;
					int front = 0, back = faces;
					for (int q = 0; q < quads; q++) {
						order[isFace[q] ? front++ : back++] = q;
					}
					// Group the side-strip quads by their face normal so transformNormal runs once per side.
					if (uniform) {
						sortByNormal(order, faces, quads);
					}
				}
			}

			float[] rPos = new float[quads * 12];
			float[] rUv = new float[quads * 8];
			int[] rColor = new int[quads * 4];
			int[] rLight = new int[quads * 4];
			float[] rNormal = new float[uniform ? quads * 3 : quads * 12];
			for (int dst = 0; dst < quads; dst++) {
				int q = order[dst];
				System.arraycopy(pos, q * 12, rPos, dst * 12, 12);
				System.arraycopy(uv, q * 8, rUv, dst * 8, 8);
				System.arraycopy(color, q * 4, rColor, dst * 4, 4);
				System.arraycopy(light, q * 4, rLight, dst * 4, 4);
				if (uniform) {
					rNormal[dst * 3] = normal[q * 12];
					rNormal[dst * 3 + 1] = normal[q * 12 + 1];
					rNormal[dst * 3 + 2] = normal[q * 12 + 2];
				} else {
					System.arraycopy(normal, q * 12, rNormal, dst * 12, 12);
				}
			}
			return new Section(renderType, quads, faceCount, uniform, rPos, rUv, rColor, rLight, rNormal);
		}

		private void sortByNormal(int[] order, int from, int to) {
			for (int i = from + 1; i < to; i++) {
				int q = order[i];
				int key = normalKey(q);
				int j = i - 1;
				while (j >= from && normalKey(order[j]) > key) {
					order[j + 1] = order[j];
					j--;
				}
				order[j + 1] = q;
			}
		}

		private int normalKey(int q) {
			int b = q * 12;
			int nx = Math.round(normal[b] * 100);
			int ny = Math.round(normal[b + 1] * 100);
			int nz = Math.round(normal[b + 2] * 100);
			return ((nx + 128) << 16) | ((ny + 128) << 8) | (nz + 128);
		}
	}
}
