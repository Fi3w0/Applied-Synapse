package com.fiw.synapse.clienttest;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.LinkedHashMap;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** Keep the first GUI batch alive while a mesh submits the rest. */
final class VertexCapture extends MultiBufferSource.BufferSource {
	private BufferBuilder first;
	private BufferBuilder rest;

	VertexCapture() {
		super(new BufferBuilder(16384), new LinkedHashMap<>());
	}

	@Override
	public VertexConsumer getBuffer(RenderType type) {
		if (first == null) {
			first = begin(type);
			return first;
		}
		if (rest == null) {
			rest = begin(type);
		}
		return rest;
	}

	private static BufferBuilder begin(RenderType type) {
		var buffer = new BufferBuilder(16384);
		buffer.begin(type.mode(), type.format());
		return buffer;
	}

	ByteBuffer first() {
		var built = first.end();
		var vertices = built.vertexBuffer();
		var copy = ByteBuffer.allocate(vertices.remaining()).order(ByteOrder.nativeOrder()).put(vertices).flip();
		built.release();
		return copy;
	}
}
