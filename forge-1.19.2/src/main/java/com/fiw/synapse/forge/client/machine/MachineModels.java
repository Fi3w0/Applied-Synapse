package com.fiw.synapse.forge.client.machine;

import java.util.List;
import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.machine.MachineRenderer;
import com.fiw.synapse.client.machine.Motion;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

/** Which machine block has which moving part, and how it moves. */
public final class MachineModels {
	private record Machine<T extends BlockEntity>(Supplier<BlockEntityType<T>> type,
			ResourceLocation off, ResourceLocation on, Motion motion) {
		void register(EntityRenderersEvent.RegisterRenderers event) {
			event.registerBlockEntityRenderer(type.get(), context -> new MachineRenderer<>(off, on, motion));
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

	private static ResourceLocation key(String name) {
		return AppliedSynapse.id("block/" + name);
	}

	public static void register(IEventBus modEventBus) {
		modEventBus.addListener((ModelEvent.RegisterAdditional event) -> MACHINES.forEach(machine -> {
			event.register(machine.off());
			event.register(machine.on());
		}));
		modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> MACHINES.forEach(machine -> machine.register(event)));
	}

	private MachineModels() {
	}
}
