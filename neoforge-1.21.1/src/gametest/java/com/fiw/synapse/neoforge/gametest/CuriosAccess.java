package com.fiw.synapse.neoforge.gametest;

import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.capabilities.EntityCapability;

/** Puts an item into a player's Curios slots through Curios' item handler capability. */
final class CuriosAccess {
	private static final EntityCapability<IItemHandler, Void> ITEM_HANDLER = EntityCapability
			.createVoid(ResourceLocation.fromNamespaceAndPath("curios", "item_handler"), IItemHandler.class);

	private CuriosAccess() {
	}

	/**
	 * Returns how many were inserted, or -1 when the player has no Curios handler. A mock player
	 * never logs in, so Curios has not given it slots yet; this loads them first, by reflection
	 * since the mod has no compile dependency on Curios.
	 */
	static int insert(Player player, ItemStack stack) throws ReflectiveOperationException {
		Class<?> inventoryType = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
		var inventoryCapability = (EntityCapability<?, Void>) Class
				.forName("top.theillusivec4.curios.api.CuriosCapability").getField("INVENTORY").get(null);
		Object inventory = player.getCapability(inventoryCapability);
		if (inventory != null) {
			inventoryType.getMethod("reset").invoke(inventory);
		}
		IItemHandler handler = player.getCapability(ITEM_HANDLER);
		if (handler == null) {
			return -1;
		}
		return stack.getCount() - ItemHandlerHelper.insertItem(handler, stack.copy(), false).getCount();
	}
}
