package com.fiw.synapse.holo;

import java.util.function.Supplier;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Shared handles to the ME Holo Terminal block and its block entity. */
public final class HoloContent {
	public static Supplier<Block> block = () -> {
		throw new IllegalStateException("Holo Terminal not registered yet");
	};
	public static Supplier<BlockEntityType<HoloTerminalBlockEntity>> blockEntity = () -> {
		throw new IllegalStateException("Holo Terminal not registered yet");
	};

	private HoloContent() {
	}
}
