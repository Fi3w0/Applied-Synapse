package com.fiw.synapse.encrypted;

import java.util.function.Supplier;

import com.fiw.synapse.ItemStackTemplate;
import com.fiw.synapse.ItemTagData;

import net.minecraft.world.item.Item;

/** Registered objects of the Encrypted Storage Cell. The loader module fills these in. */
public final class EncryptedContent {
	public static Supplier<Item> item;
	/** The AE2 storage cell sealed inside, with its contents. */
	public static final ItemTagData<ItemStackTemplate> sealedCell = new ItemTagData<>("sealed_cell",
			ItemStackTemplate.CODEC);
	public static final ItemTagData<CellOwner> owner = ItemTagData.lenient("cell_owner", CellOwner.CODEC,
			CellOwner.UNREADABLE);
	/** AE per tick on top of the sealed cell's own idle draw. */
	public static final double EXTRA_DRAIN = 0.5;

	private EncryptedContent() {
	}
}
