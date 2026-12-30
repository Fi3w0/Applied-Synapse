package com.fiw.synapse.client.compat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import appeng.api.client.AEStackRendering;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/**
 * The drawing calls the mod's screens and HUD use, under the names later versions give them. Minecraft 1.19.2
 * draws through loose helpers around a pose, and its own item drawing does not follow that pose.
 */
public class GuiGraphics {
	/** How far items stand in front of the panel. */
	private static final int ITEM_DEPTH = 150;
	private static final int SHEET = 256;

	/** See-through boxes that respect what stands in front of them. */
	public static final RenderType BOXES = Types.boxes();

	private static final class Types extends RenderStateShard {
		private Types() {
			super("", () -> {
			}, () -> {
			});
		}

		static RenderType boxes() {
			return RenderType.create("applied_synapse_gui", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256,
					false, false, RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
							.setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
							.createCompositeState(false));
		}
	}

	private record Area(int left, int top, int right, int bottom) {
		Area inside(Area other) {
			int x = Math.max(left, other.left);
			int y = Math.max(top, other.top);
			return new Area(x, y, Math.max(x, Math.min(right, other.right)), Math.max(y, Math.min(bottom, other.bottom)));
		}
	}

	private final Minecraft minecraft;
	private final PoseStack pose;
	private final MultiBufferSource.BufferSource buffers;
	private final Deque<Area> areas = new ArrayDeque<>();
	private boolean collecting;

	public GuiGraphics(Minecraft minecraft, PoseStack pose, MultiBufferSource.BufferSource buffers) {
		this.minecraft = minecraft;
		this.pose = pose;
		this.buffers = buffers;
	}

	public GuiGraphics(Minecraft minecraft, MultiBufferSource.BufferSource buffers) {
		this(minecraft, new PoseStack(), buffers);
	}

	public GuiGraphics(PoseStack pose) {
		this(Minecraft.getInstance(), pose, Minecraft.getInstance().renderBuffers().bufferSource());
	}

	public PoseStack pose() {
		return pose;
	}

	public MultiBufferSource.BufferSource bufferSource() {
		return buffers;
	}

	public int guiWidth() {
		return minecraft.getWindow().getGuiScaledWidth();
	}

	public int guiHeight() {
		return minecraft.getWindow().getGuiScaledHeight();
	}

	/** Where a point of the current pose is on the screen. The panel's corner is in the game's own pose, not in ours. */
	public Vector3f onScreen(float x, float y) {
		Vector4f at = new Vector4f(x, y, 0, 1);
		at.transform(pose.last().pose());
		at.transform(RenderSystem.getModelViewMatrix());
		return new Vector3f(at.x(), at.y(), at.z());
	}

	public void flush() {
		RenderSystem.disableDepthTest();
		buffers.endBatch();
		RenderSystem.enableDepthTest();
	}

	/** Draws everything in {@code drawing} as one batch. */
	public void drawManaged(Runnable drawing) {
		flush();
		collecting = true;
		drawing.run();
		collecting = false;
		flush();
	}

	private void drawn() {
		if (!collecting) {
			flush();
		}
	}

	public void setColor(float red, float green, float blue, float alpha) {
		drawn();
		RenderSystem.setShaderColor(red, green, blue, alpha);
	}

	public void fill(int left, int top, int right, int bottom, int color) {
		fill(left, top, right, bottom, 0, color);
	}

	public void fill(int left, int top, int right, int bottom, int depth, int color) {
		Matrix4f at = pose.last().pose();
		var vertices = buffers.getBuffer(BOXES);
		int x0 = Math.min(left, right);
		int x1 = Math.max(left, right);
		int y0 = Math.min(top, bottom);
		int y1 = Math.max(top, bottom);
		vertices.vertex(at, x0, y0, depth).color(color).endVertex();
		vertices.vertex(at, x0, y1, depth).color(color).endVertex();
		vertices.vertex(at, x1, y1, depth).color(color).endVertex();
		vertices.vertex(at, x1, y0, depth).color(color).endVertex();
		drawn();
	}

	public void renderOutline(int x, int y, int width, int height, int color) {
		fill(x, y, x + width, y + 1, color);
		fill(x, y + height - 1, x + width, y + height, color);
		fill(x, y + 1, x + 1, y + height - 1, color);
		fill(x + width - 1, y + 1, x + width, y + height - 1, color);
	}

	public int drawString(Font font, @Nullable String text, int x, int y, int color, boolean shadow) {
		return text == null ? 0 : drawString(font, Component.literal(text).getVisualOrderText(), x, y, color, shadow);
	}

	public int drawString(Font font, Component text, int x, int y, int color, boolean shadow) {
		return drawString(font, text.getVisualOrderText(), x, y, color, shadow);
	}

	public int drawString(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
		int end = font.drawInBatch(text, x, y, color, shadow, pose.last().pose(), buffers, false, 0,
				LightTexture.FULL_BRIGHT);
		drawn();
		return end;
	}

	/** A part of a 256 by 256 sheet. */
	public void blit(ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
		blit(texture, x, y, u, v, width, height, SHEET, SHEET);
	}

	public void blit(ResourceLocation texture, int x, int y, float u, float v, int width, int height, int sheetWidth,
			int sheetHeight) {
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		RenderSystem.setShaderTexture(0, texture);
		GuiComponent.blit(pose, x, y, u, v, width, height, sheetWidth, sheetHeight);
	}

	/** Every call narrows the area of the one before it. */
	public void enableScissor(int left, int top, int right, int bottom) {
		Area area = new Area(left, top, right, bottom);
		areas.push(areas.isEmpty() ? area : area.inside(areas.peek()));
		scissor();
	}

	public void disableScissor() {
		areas.pop();
		scissor();
	}

	private void scissor() {
		drawn();
		Area area = areas.peek();
		if (area == null) {
			GuiComponent.disableScissor();
		} else {
			GuiComponent.enableScissor(area.left, area.top, area.right, area.bottom);
		}
	}

	public void renderItem(ItemStack stack, int x, int y) {
		renderItem(minecraft.player, stack, x, y, 0);
	}

	/** Without what an item shows for the player holding it, such as a compass needle. */
	public void renderFakeItem(ItemStack stack, int x, int y) {
		renderItem(null, stack, x, y, 0);
	}

	public void renderItem(@Nullable LivingEntity holder, ItemStack stack, int x, int y, int seed) {
		if (stack.isEmpty()) {
			return;
		}
		var renderer = minecraft.getItemRenderer();
		var model = renderer.getModel(stack, minecraft.level, holder, seed);
		pose.pushPose();
		pose.translate(x + 8, y + 8, ITEM_DEPTH);
		// Only the shape is turned over, not the way it catches the light.
		pose.mulPoseMatrix(Matrix4f.createScaleMatrix(1, -1, 1));
		pose.scale(16, 16, 16);
		boolean flat = !model.usesBlockLight();
		if (flat) {
			Lighting.setupForFlatItems();
		}
		renderer.render(stack, ItemTransforms.TransformType.GUI, false, pose, buffers, LightTexture.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY, model);
		RenderSystem.enableDepthTest();
		buffers.endBatch();
		if (flat) {
			Lighting.setupFor3DItems();
		}
		pose.popPose();
	}

	/** The count, wear and cooldown, always at the place itself: the game does not use the pose for them. */
	public void renderItemDecorations(Font font, ItemStack stack, int x, int y) {
		minecraft.getItemRenderer().renderGuiItemDecorations(font, stack, x, y);
	}

	/** Any item, fluid or other key of AE2, 16 by 16. */
	public void renderKey(AEKey key, int x, int y) {
		if (key instanceof AEItemKey item) {
			renderItem(item.toStack(), x, y);
		} else {
			AEStackRendering.drawInGui(minecraft, pose, x, y, 0, key);
		}
	}

	public void renderTooltip(Font font, List<FormattedCharSequence> lines, int x, int y) {
		if (minecraft.screen != null) {
			int width = lines.stream().mapToInt(font::width).max().orElse(0);
			minecraft.screen.renderTooltip(pose, lines, Tooltips.inside(minecraft.screen, width, x), y);
		}
	}

	public void renderComponentTooltip(Font font, List<Component> lines, int x, int y) {
		if (minecraft.screen != null) {
			int width = lines.stream().mapToInt(font::width).max().orElse(0);
			minecraft.screen.renderComponentTooltip(pose, lines, Tooltips.inside(minecraft.screen, width, x), y);
		}
	}
}
