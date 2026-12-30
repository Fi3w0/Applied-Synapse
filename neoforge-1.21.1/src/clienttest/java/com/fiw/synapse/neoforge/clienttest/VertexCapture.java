package com.fiw.synapse.neoforge.clienttest;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.LinkedHashMap;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** Keep the first GUI batch alive while a mesh submits the rest. */
final class VertexCapture extends MultiBufferSource.BufferSource {
	private BufferBuilder first;
	private final ByteBufferBuilder extra = new ByteBufferBuilder(16384);
	private BufferBuilder rest;

	VertexCapture() {
		super(new ByteBufferBuilder(16384), new LinkedHashMap<>());
	}

	@Override
	public VertexConsumer getBuffer(RenderType type) {
		if (first == null) {
			first = new BufferBuilder(sharedBuffer, type.mode(), type.format());
			return first;
		}
		if (rest == null) {
			rest = new BufferBuilder(extra, type.mode(), type.format());
		}
		return rest;
	}

	ByteBuffer first() {
		try (sharedBuffer; extra; var built = first.buildOrThrow()) {
			var vertices = built.vertexBuffer();
			return ByteBuffer.allocate(vertices.remaining()).order(ByteOrder.nativeOrder()).put(vertices).flip();
		}
	}
}
