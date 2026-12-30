package com.fiw.synapse.pylon;

import java.util.function.Supplier;

import com.fiw.synapse.core.ring.PylonSettings;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Registered objects of the Charging Pylon. The loader module fills these in. */
public final class PylonContent {
	public static Supplier<Block> block;
	public static Supplier<BlockEntityType<ChargingPylonBlockEntity>> blockEntity;
	public static Supplier<PylonSettings> settings = () -> PylonSettings.DEFAULT;

	private PylonContent() {
	}
}
