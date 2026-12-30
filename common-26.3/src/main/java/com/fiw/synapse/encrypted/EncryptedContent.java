package com.fiw.synapse.encrypted;

import java.util.function.Supplier;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;

/** Registered objects of the Encrypted Storage Cell. The loader module fills these in. */
public final class EncryptedContent {
	public static Supplier<Item> item;
	/** The AE2 storage cell sealed inside, with its contents. */
	public static Supplier<DataComponentType<ItemStackTemplate>> sealedCell;
	public static Supplier<DataComponentType<CellOwner>> owner;
	/** AE per tick on top of the sealed cell's own idle draw. */
	public static final double EXTRA_DRAIN = 0.5;

	private EncryptedContent() {
	}
}
