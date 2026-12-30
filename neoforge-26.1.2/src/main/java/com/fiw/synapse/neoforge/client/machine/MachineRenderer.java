package com.fiw.synapse.neoforge.client.machine;

import java.util.Objects;

import com.fiw.synapse.machine.MachineBlock;
import com.mojang.blaze3d.vertex.PoseStack;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/** Draws the moving part of a machine block over its still model. */
final class MachineRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, MachineRenderer.State> {
	static final class State extends BlockEntityRenderState {
		final BlockModelRenderState part = new BlockModelRenderState();
		boolean on;
		float time;
	}

	private final BlockStateModel off;
	private final BlockStateModel on;
	private final Motion motion;

	MachineRenderer(StandaloneModelKey<BlockStateModelPart> off, StandaloneModelKey<BlockStateModelPart> on,
			Motion motion) {
		var models = Minecraft.getInstance().getModelManager();
		this.off = new SingleVariant(Objects.requireNonNull(models.getStandaloneModel(off)));
		this.on = new SingleVariant(Objects.requireNonNull(models.getStandaloneModel(on)));
		this.motion = motion;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T machine, State state, float partialTick, Vec3 camera,
			@Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(machine, state, partialTick, camera, crumbling);
		var level = machine.getLevel();
		var pos = machine.getBlockPos();
		var block = machine.getBlockState();
		state.on = block.hasProperty(MachineBlock.POWERED) && block.getValue(MachineBlock.POWERED);
		// Machines side by side should not move as one, so each starts at its own moment.
		int offset = Math.floorMod(pos.hashCode(), 40) * 16;
		state.time = state.on && level != null ? level.getGameTime() % 24000L + offset + partialTick : 0.0F;
		var model = state.on ? on : off;
		var tint = (BlockAndTintGetter) level;
		var parts = state.part.setupModel(new Matrix4f(),
				model.hasMaterialFlag(tint, pos, block, BakedQuad.FLAG_TRANSLUCENT));
		model.collectParts(tint, pos, block, state.part.scratchRandomSource(42L), parts);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		motion.draw(state.time, state.on, pose,
				() -> state.part.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0));
	}
}
