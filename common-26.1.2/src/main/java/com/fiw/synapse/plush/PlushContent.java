package com.fiw.synapse.plush;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Shared handles to the two decorative plush blocks. Populated during loader registration. */
public final class PlushContent {
	public static Supplier<Block> fi3w0Plush = () -> {
		throw new IllegalStateException("Plush blocks not registered yet");
	};
	public static Supplier<Block> pufferfishPlush = () -> {
		throw new IllegalStateException("Plush blocks not registered yet");
	};

	/** Draws the pixels over a clicked Fi3w0 plush. Only a client fills it in. */
	public static BiConsumer<Level, BlockPos> burst = (level, pos) -> {
	};

	private PlushContent() {
	}
}
