package com.fiw.synapse.client.holo;

import java.util.WeakHashMap;

import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.AABB;

/**
 * Projects a turning fluix core above a powered ME Holo Terminal, with the network's top items in orbit
 * around it. Unfolds from the lens with power and folds back without.
 */
public final class HoloTerminalRenderer implements BlockEntityRenderer<HoloTerminalBlockEntity> {
	/** Counts of item types whose line is remembered. */
	private static final int MAX_COUNTS = 64;

	private final Font font;
	private final CoreProjection projection = new CoreProjection();
	private final WeakHashMap<HoloTerminalBlockEntity, HoloMotion> history = new WeakHashMap<>();
	private final HoloRenderState state = new HoloRenderState();
	/** The lines and widths as laid out in {@link #language} and {@link #glyphs}. */
	private final Int2ObjectMap<FormattedCharSequence> types = new Int2ObjectOpenHashMap<>();
	private final Int2IntMap typeWidths = new Int2IntOpenHashMap();
	private Language language;
	private BakedModel missingModel;
	private int glyphs;
	private FormattedCharSequence title;
	private int titleWidth;
	private FormattedCharSequence locked;
	private int lockedWidth;

	public HoloTerminalRenderer(BlockEntityRendererProvider.Context context) {
		this.font = context.getFont();
	}

	/** Translucent no-depth-write beam layer, registered as a fixed buffer so multiple holograms batch together. */
	public static RenderType beamRenderType() {
		return HoloDraw.BEAM;
	}

	private static Component line(String key, Object... args) {
		return Component.translatable("gui.applied_synapse.holo_terminal." + key, args);
	}

	/** The line under the hologram. */
	public static Component footer(int types) {
		return types == 1 ? line("one_type") : line("types", types);
	}

	private void label(HoloRenderState state, int count) {
		Minecraft client = Minecraft.getInstance();
		Language now = Language.getInstance();
		BakedModel nowMissing = client.getModelManager().getMissingModel();
		var options = client.options;
		int nowGlyphs = (options.forceUnicodeFont().get() ? 1 : 0) | (options.japaneseGlyphVariants().get() ? 2 : 0);
		if (language != now || missingModel != nowMissing || glyphs != nowGlyphs || types.size() >= MAX_COUNTS) {
			language = now;
			missingModel = nowMissing;
			glyphs = nowGlyphs;
			title = line("header").getVisualOrderText();
			titleWidth = font.width(title);
			locked = line("lockdown").getVisualOrderText();
			lockedWidth = font.width(locked);
			types.clear();
			typeWidths.clear();
		}
		if (state.lockdown) {
			state.header = locked;
			state.headerWidth = lockedWidth;
		} else {
			state.header = title;
			state.headerWidth = titleWidth;
		}
		FormattedCharSequence line = types.get(count);
		if (line == null) {
			line = footer(count).getVisualOrderText();
			types.put(count, line);
			typeWidths.put(count, font.width(line));
		}
		state.footer = line;
		state.footerWidth = typeWidths.get(count);
	}

	@Override
	public void render(HoloTerminalBlockEntity terminal, float partialTick, PoseStack pose, MultiBufferSource buffers,
			int light, int overlay) {
		var cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		if (terminal.getLevel() == null) {
			state.active = false;
			return;
		}
		var blockState = terminal.getBlockState();
		state.active = blockState.hasProperty(HoloTerminalBlock.POWERED)
				&& blockState.getValue(HoloTerminalBlock.POWERED);
		state.facing = blockState.hasProperty(HoloTerminalBlock.FACING)
				? blockState.getValue(HoloTerminalBlock.FACING)
				: Direction.NORTH;
		state.lockdown = terminal.isLockdown();
		HoloMotion motion = history.get(terminal);
		if (motion == null) {
			motion = new HoloMotion(projection);
			history.put(terminal, motion);
		}
		motion.extract(terminal, state, partialTick, cameraPos);
		if (state.active) {
			label(state, motion.shownTypes);
			state.draw.submit(state, pose, buffers, yawFor(state.facing));
		}
	}

	/** The hologram stands above its block, and stays when only that is in view. Neo asks for this. */
	@Override
	public AABB getRenderBoundingBox(HoloTerminalBlockEntity terminal) {
		return new AABB(terminal.getBlockPos()).expandTowards(0, 1, 0);
	}

	private static float yawFor(Direction facing) {
		return switch (facing) {
			case SOUTH -> 0.0F;
			case WEST -> 270.0F;
			case NORTH -> 180.0F;
			case EAST -> 90.0F;
			default -> 0.0F;
		};
	}
}
