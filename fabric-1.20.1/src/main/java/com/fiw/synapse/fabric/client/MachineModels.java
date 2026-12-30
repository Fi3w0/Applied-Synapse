package com.fiw.synapse.fabric.client;

import java.util.List;
import java.util.stream.Stream;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.machine.MachineRenderer;
import com.fiw.synapse.client.machine.Motion;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Which machine block has which moving part, and how it moves. */
public final class MachineModels {
	private static final List<String> PARTS = List.of("me_stock_keeper_cube", "me_crafting_queue_job",
			"me_security_station_card", "charging_pylon_coil");

	static void register() {
		renderer(StockContent.blockEntity.get(), PARTS.get(0), Motion::stock);
		renderer(CraftingQueueContent.blockEntity.get(), PARTS.get(1), Motion::jobs);
		renderer(SecurityContent.blockEntity.get(), PARTS.get(2), Motion::card);
		renderer(PylonContent.blockEntity.get(), PARTS.get(3), Motion::coils);
	}

	private static <T extends BlockEntity> void renderer(BlockEntityType<T> type, String part, Motion motion) {
		BlockEntityRenderers.register(type, context -> new MachineRenderer<>(key(part), key(part + "_on"), motion));
	}

	private static ResourceLocation key(String name) {
		return AppliedSynapse.id("block/" + name);
	}

	public static List<ResourceLocation> parts() {
		return PARTS.stream().flatMap(part -> Stream.of(key(part), key(part + "_on"))).toList();
	}

	private MachineModels() {
	}
}
