package com.fiw.synapse.fabric;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.machine.MachineBlock;
import com.fiw.synapse.machine.NetworkBlockEntity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.items.parts.PartItem;

/** The mod's registries, shared by every part's registration, and the kinds of entries they repeat. */
public final class Registers {
	static final float BLAST_RESISTANCE = 11;

	public static final Entries<Block> BLOCKS = new Entries<>(BuiltInRegistries.BLOCK);
	public static final Entries<Item> ITEMS = new Entries<>(BuiltInRegistries.ITEM);
	public static final Entries<MenuType<?>> MENUS = new Entries<>(BuiltInRegistries.MENU);
	public static final Entries<BlockEntityType<?>> BLOCK_ENTITIES = new Entries<>(BuiltInRegistries.BLOCK_ENTITY_TYPE);
	public static final Entries<LootItemFunctionType> LOOT_FUNCTIONS = new Entries<>(BuiltInRegistries.LOOT_FUNCTION_TYPE);

	/** Our entries of one of the game's registries, in the order they were added. */
	public static final class Entries<T> {
		private final Registry<T> registry;
		private final List<T> added = new ArrayList<>();

		public Entries(Registry<T> registry) {
			this.registry = registry;
		}

		public <V extends T> Supplier<V> register(String name, Supplier<V> value) {
			V entry = Registry.register(registry, AppliedSynapse.id(name), value.get());
			added.add(entry);
			return () -> entry;
		}

		public Stream<T> stream() {
			return added.stream();
		}
	}

	public record Machine<E extends NetworkBlockEntity>(Supplier<Block> block, Supplier<BlockEntityType<E>> entity) {
	}

	public static <E extends NetworkBlockEntity> Machine<E> machine(String name,
			Function<BlockBehaviour.Properties, Block> block, BlockEntityType.BlockEntitySupplier<E> entity) {
		return machine(name, block, entity, BLAST_RESISTANCE, MachineBlock::light);
	}

	public static <E extends NetworkBlockEntity> Machine<E> machine(String name,
			Function<BlockBehaviour.Properties, Block> block, BlockEntityType.BlockEntitySupplier<E> entity,
			float blastResistance, ToIntFunction<BlockState> light) {
		Supplier<Block> registered = BLOCKS.register(name, () -> block.apply(
				BlockBehaviour.Properties.of().strength(2.2F, blastResistance)
						.sound(SoundType.METAL).noOcclusion().lightLevel(light)));
		ITEMS.register(name, () -> new BlockItem(registered.get(), new Item.Properties()));
		return new Machine<>(registered,
				BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder.of(entity, registered.get()).build(null)));
	}

	public static <P extends IPart> Supplier<PartItem<P>> part(String name, Class<P> type,
			Function<IPartItem<P>, P> factory) {
		return ITEMS.register(name, () -> new PartItem<>(new Item.Properties(), type, factory));
	}

	public static <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory) {
		return item(name, factory, new Item.Properties());
	}

	public static <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory,
			Item.Properties properties) {
		return ITEMS.register(name, () -> factory.apply(properties));
	}

	public static <M extends AbstractContainerMenu> Supplier<MenuType<M>> menu(String name,
			MenuType.MenuSupplier<M> client) {
		return MENUS.register(name, () -> new MenuType<>(client, FeatureFlags.DEFAULT_FLAGS));
	}

	private Registers() {
	}
}
