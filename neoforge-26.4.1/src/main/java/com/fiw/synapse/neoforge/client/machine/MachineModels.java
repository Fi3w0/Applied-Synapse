package com.fiw.synapse.neoforge.client.machine;

import java.util.List;
import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Which machine block has which moving part, and how it moves. */
public final class MachineModels {
	private record Machine<T extends BlockEntity>(Supplier<BlockEntityType<T>> type,
			StandaloneModelKey<BlockStateModelPart> off, StandaloneModelKey<BlockStateModelPart> on, Motion motion) {
		void register(RegisterEvent.RegisterHelper<BlockEntityRendererProvider<?, ?>> helper) {
			BlockEntityRendererProvider<T, MachineRenderer.State> provider = context -> new MachineRenderer<>(off, on, motion);
			helper.register(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type.get()), provider);
		}
	}

	private static final List<Machine<?>> MACHINES = List.of(
			machine(() -> StockContent.blockEntity.get(), "me_stock_keeper_cube", Motion::stock),
			machine(() -> CraftingQueueContent.blockEntity.get(), "me_crafting_queue_job", Motion::jobs),
			machine(() -> SecurityContent.blockEntity.get(), "me_security_station_card", Motion::card),
			machine(() -> PylonContent.blockEntity.get(), "charging_pylon_coil", Motion::coils));

	private static <T extends BlockEntity> Machine<T> machine(Supplier<BlockEntityType<T>> type, String part,
			Motion motion) {
		return new Machine<>(type, key(part), key(part + "_on"), motion);
	}

	private static StandaloneModelKey<BlockStateModelPart> key(String name) {
		return new StandaloneModelKey<>(AppliedSynapse.id("block/" + name)::toString);
	}

	public static void register(IEventBus modEventBus) {
		modEventBus.addListener(ModelEvent.RegisterStandalone.class, event -> MACHINES.forEach(machine -> {
			add(event, machine.off());
			add(event, machine.on());
		}));
		modEventBus.addListener(RegisterEvent.class, event -> event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
				helper -> MACHINES.forEach(machine -> machine.register(helper))));
	}

	private static void add(ModelEvent.RegisterStandalone event, StandaloneModelKey<BlockStateModelPart> key) {
		event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(
				Identifier.parse(key.getName())));
	}

	private MachineModels() {
	}
}
