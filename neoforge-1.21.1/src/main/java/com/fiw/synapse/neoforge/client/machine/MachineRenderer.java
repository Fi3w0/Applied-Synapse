package com.fiw.synapse.neoforge.client.machine;

import com.fiw.synapse.machine.MachineBlock;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Draws the moving part of a machine block over its still model. */
record MachineRenderer<T extends BlockEntity>(ModelResourceLocation off, ModelResourceLocation on, Motion motion)
		implements BlockEntityRenderer<T> {
	@Override
	public void render(T machine, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		var client = Minecraft.getInstance();
		var level = machine.getLevel();
		var block = machine.getBlockState();
		boolean powered = block.hasProperty(MachineBlock.POWERED) && block.getValue(MachineBlock.POWERED);
		int offset = Math.floorMod(machine.getBlockPos().hashCode(), 40) * 16;
		float time = powered && level != null ? level.getGameTime() % 24000L + offset + partial : 0;
		var model = client.getModelManager().getModel(powered ? on : off);
		// The entity sheet shades each face by its direction; the terrain type leaves that to the chunk builder.
		var vertices = buffers.getBuffer(Sheets.cutoutBlockSheet());
		motion.draw(time, powered, pose, () -> client.getBlockRenderer().getModelRenderer()
				.renderModel(pose.last(), vertices, block, model, 1, 1, 1, light, overlay));
	}
}
