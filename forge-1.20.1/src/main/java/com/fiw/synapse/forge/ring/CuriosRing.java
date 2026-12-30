package com.fiw.synapse.forge.ring;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.ring.WornItems;
import com.fiw.synapse.ring.WornStack;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandlerModifiable;

/**
 * Worn items in Curios 5 slots (Forge 1.20.1). Only loaded when Curios is present, with no compile
 * dependency on it.
 */
final class CuriosRing implements WornItems {
	private static final Method GET_CURIOS_INVENTORY;
	private static final Method GET_EQUIPPED;

	static {
		Method inv = null;
		Method equipped = null;
		try {
			Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
			inv = api.getMethod("getCuriosInventory", LivingEntity.class);
			Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
			equipped = handler.getMethod("getEquippedCurios");
		} catch (ReflectiveOperationException e) {
			AppliedSynapse.LOGGER.warn("Curios inventory API not available", e);
		}
		GET_CURIOS_INVENTORY = inv;
		GET_EQUIPPED = equipped;
	}

	@Override
	public List<WornStack> find(Player player, Predicate<ItemStack> which) {
		IItemHandlerModifiable slots = slots(player);
		if (slots == null) {
			return List.of();
		}
		List<WornStack> found = null;
		for (int index = 0; index < slots.getSlots(); index++) {
			ItemStack stack = slots.getStackInSlot(index);
			if (!stack.isEmpty() && which.test(stack)) {
				if (found == null) {
					found = new ArrayList<>(1);
				}
				found.add(new WornStack(stack.copy(), new Saver(slots, index)));
			}
		}
		return found == null ? List.of() : found;
	}

	private static IItemHandlerModifiable slots(Player player) {
		if (GET_CURIOS_INVENTORY == null || GET_EQUIPPED == null) {
			return null;
		}
		try {
			Object lazy = GET_CURIOS_INVENTORY.invoke(null, player);
			if (lazy instanceof LazyOptional<?> opt) {
				Object handler = opt.resolve().orElse(null);
				if (handler != null) {
					return (IItemHandlerModifiable) GET_EQUIPPED.invoke(handler);
				}
			}
		} catch (ReflectiveOperationException e) {
			return null;
		}
		return null;
	}

	private static final class Saver implements Consumer<ItemStack> {
		private final IItemHandlerModifiable handler;
		private final int slot;
		private ItemStack current;

		Saver(IItemHandlerModifiable handler, int slot) {
			this.handler = handler;
			this.slot = slot;
			current = handler.getStackInSlot(slot).copy();
		}

		@Override
		public void accept(ItemStack copy) {
			if (!ItemStack.matches(current, copy) && ItemStack.matches(current, handler.getStackInSlot(slot))) {
				handler.setStackInSlot(slot, copy.copy());
				current = copy.copy();
			}
		}
	}
}
