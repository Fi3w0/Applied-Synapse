package com.fiw.synapse.forge;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.machine.MachineBlock;
import com.fiw.synapse.machine.NetworkBlockEntity;

import net.minecraft.core.Registry;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.items.parts.PartItem;

/** The mod's deferred registers, shared by every part's registration, and the kinds of entries they repeat. */
public final class Registers {
	private static final String ID = AppliedSynapse.MOD_ID;
	static final float BLAST_RESISTANCE = 11;
	public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
	public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
	public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);
	public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister
			.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
	public static final DeferredRegister<LootItemFunctionType> LOOT_FUNCTIONS = DeferredRegister
			.create(Registry.LOOT_FUNCTION_REGISTRY, ID);

	public record Machine<E extends NetworkBlockEntity>(Supplier<Block> block, Supplier<BlockEntityType<E>> entity) {
	}

	public static <E extends NetworkBlockEntity> Machine<E> machine(String name,
			Function<BlockBehaviour.Properties, Block> block, BlockEntityType.BlockEntitySupplier<E> entity) {
		return machine(name, block, entity, BLAST_RESISTANCE, MachineBlock::light);
	}

	public static <E extends NetworkBlockEntity> Machine<E> machine(String name,
			Function<BlockBehaviour.Properties, Block> block, BlockEntityType.BlockEntitySupplier<E> entity,
			float blastResistance, ToIntFunction<BlockState> light) {
		RegistryObject<Block> registered = BLOCKS.register(name, () -> block.apply(
				BlockBehaviour.Properties.of(Material.METAL).strength(2.2F, blastResistance)
						.sound(SoundType.METAL).noOcclusion().lightLevel(light)));
		ITEMS.register(name, () -> new BlockItem(registered.get(), inTab()));
		return new Machine<>(registered,
				BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder.of(entity, registered.get()).build(null)));
	}

	/** An item shows in the creative tab and its search only when its properties name the tab. */
	public static Item.Properties inTab() {
		return new Item.Properties().tab(SynapseTab.TAB);
	}

	public static <P extends IPart> RegistryObject<PartItem<P>> part(String name, Class<P> type,
			Function<IPartItem<P>, P> factory) {
		return ITEMS.register(name, () -> new PartItem<>(inTab(), type, factory));
	}

	public static <T extends Item> RegistryObject<T> item(String name, Function<Item.Properties, T> factory) {
		return ITEMS.register(name, () -> factory.apply(inTab()));
	}

	public static <T extends Item> RegistryObject<T> item(String name, Function<Item.Properties, T> factory,
			Item.Properties properties) {
		return ITEMS.register(name, () -> factory.apply(properties));
	}

	public static <M extends AbstractContainerMenu> Supplier<MenuType<M>> menu(String name,
			MenuType.MenuSupplier<M> client) {
		return MENUS.register(name, () -> new MenuType<>(client));
	}

	static void register(IEventBus bus) {
		for (DeferredRegister<?> register : List.of(BLOCKS, ITEMS, BLOCK_ENTITIES, MENUS, LOOT_FUNCTIONS)) {
			register.register(bus);
		}
	}

	private Registers() {
	}
}
