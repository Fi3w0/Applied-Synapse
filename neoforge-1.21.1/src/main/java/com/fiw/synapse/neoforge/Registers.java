package com.fiw.synapse.neoforge;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.machine.MachineBlock;
import com.fiw.synapse.machine.NetworkBlockEntity;

import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import appeng.api.AECapabilities;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.items.parts.PartItem;

/** The mod's deferred registers, shared by every part's registration, and the kinds of entries they repeat. */
public final class Registers {
	private static final String ID = AppliedSynapse.MOD_ID;
	/** As hard to blow up as AE2's own machines. */
	static final float BLAST_RESISTANCE = 11;
	public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
	public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
	public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister
			.create(Registries.BLOCK_ENTITY_TYPE, ID);
	private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister
			.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister
			.create(Registries.CREATIVE_MODE_TAB, ID);
	private static final List<Machine<?>> MACHINES = new ArrayList<>();

	/** A network block that was registered with its item. */
	public record Machine<E extends NetworkBlockEntity>(Supplier<Block> block, Supplier<BlockEntityType<E>> entity) {
	}

	public static <E extends NetworkBlockEntity> Machine<E> machine(String name,
			Function<BlockBehaviour.Properties, Block> block, BlockEntityType.BlockEntitySupplier<E> entity) {
		return machine(name, block, entity, BLAST_RESISTANCE, MachineBlock::light);
	}

	/** The block with its item and block entity, open to cables. */
	public static <E extends NetworkBlockEntity> Machine<E> machine(String name,
			Function<BlockBehaviour.Properties, Block> block, BlockEntityType.BlockEntitySupplier<E> entity,
			float blastResistance, ToIntFunction<BlockState> light) {
		var registered = BLOCKS.registerBlock(name, block, BlockBehaviour.Properties.of().strength(2.2F, blastResistance)
				.sound(SoundType.METAL).noOcclusion().lightLevel(light));
		ITEMS.registerSimpleBlockItem(name, registered);
		Machine<E> machine = new Machine<>(registered,
				BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder.of(entity, registered.get()).build(null)));
		MACHINES.add(machine);
		return machine;
	}

	/** The item of a cable part. */
	public static <P extends IPart> DeferredItem<PartItem<P>> part(String name, Class<P> type,
			Function<IPartItem<P>, P> factory) {
		return ITEMS.registerItem(name, properties -> new PartItem<>(properties, type, factory));
	}

	/** A menu that the client opens with nothing but its id. AE2's own menu types come from its builder. */
	public static <M extends AbstractContainerMenu> Supplier<MenuType<M>> menu(String name,
			MenuType.MenuSupplier<M> client) {
		return MENUS.register(name, () -> new MenuType<>(client, FeatureFlags.DEFAULT_FLAGS));
	}

	/** Data on an item that is saved and that clients see. */
	public static <T> Supplier<DataComponentType<T>> component(String name, Codec<T> codec,
			StreamCodec<? super RegistryFriendlyByteBuf, T> network) {
		return COMPONENTS.registerComponentType(name,
				builder -> builder.persistent(codec).networkSynchronized(network));
	}

	/**
	 * The same for an item that must outlive a value nobody can read: Minecraft drops the whole item when one
	 * of its values fails, so {@code unreadable} is read instead.
	 */
	public static <T> Supplier<DataComponentType<T>> component(String name, Codec<T> codec,
			StreamCodec<? super RegistryFriendlyByteBuf, T> network, T unreadable) {
		return component(name, LenientCodecs.orElse(codec, unreadable, error -> AppliedSynapse.LOGGER
				.warn("The {} of an item cannot be read and is reset: {}", name, error)), network);
	}

	/** Call after every part has added its entries. */
	static void register(IEventBus bus) {
		TABS.register(SynapseTab.KEY.location().getPath(), SynapseTab::build);
		for (DeferredRegister<?> register : List.of(BLOCKS, ITEMS, BLOCK_ENTITIES, MENUS, COMPONENTS, TABS)) {
			register.register(bus);
		}
		bus.addListener(RegisterCapabilitiesEvent.class, event -> MACHINES.forEach(machine -> event
				.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, machine.entity().get(),
						(entity, context) -> entity)));
	}

	private Registers() {
	}
}
