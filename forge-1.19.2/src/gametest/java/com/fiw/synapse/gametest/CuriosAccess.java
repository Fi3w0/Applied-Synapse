package com.fiw.synapse.gametest;

import net.minecraftforge.common.util.LazyOptional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.IItemHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;


/** Puts an item into a player's Curios slots through Curios' item handler capability. */
final class CuriosAccess {
	private static final String CAPABILITIES = "top.theillusivec4.curios.api.CuriosCapability";

	private CuriosAccess() {
	}

	/**
	 * Returns how many were inserted, or -1 when the player has no Curios handler. A mock player
	 * never logs in, so Curios has not given it slots yet; this loads them first, by reflection
	 * since the mod has no compile dependency on Curios.
	 */
	static int insert(Player player, ItemStack stack) throws ReflectiveOperationException {
		Class<?> inventoryType = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
		Object inventory = player.getCapability(capability("INVENTORY")).orElse(null);
		if (inventory == null) {
			return -1;
		}
		inventoryType.getMethod("reset").invoke(inventory);
		Object helper = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosHelper").invoke(null);
		var slots = (LazyOptional<?>) Class.forName("top.theillusivec4.curios.api.type.util.ICuriosHelper")
				.getMethod("getEquippedCurios", LivingEntity.class).invoke(helper, player);
		IItemHandler handler = (IItemHandler) slots.resolve().orElseThrow();
		return stack.getCount() - ItemHandlerHelper.insertItem(handler, stack.copy(), false).getCount();
	}

	@SuppressWarnings("unchecked")
	private static Capability<Object> capability(String name) throws ReflectiveOperationException {
		return (Capability<Object>) Class.forName(CAPABILITIES).getField(name).get(null);
	}
}
