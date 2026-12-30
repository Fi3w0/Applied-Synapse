package com.fiw.synapse.p2p;

import java.util.function.Supplier;

import com.fiw.synapse.grid.GridLink;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Registry holders for the P2P Manager Card, filled by the loader module. */
public final class P2PContent {
	public static Supplier<Item> managerCard;
	public static Supplier<MenuType<P2PManagerMenu>> managerMenu;
	public static Supplier<DataComponentType<GridLink>> binding;

	private P2PContent() {
	}
}
