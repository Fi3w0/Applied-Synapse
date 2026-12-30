package com.fiw.synapse.neoforge.ring;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.ring.WornItems;
import com.fiw.synapse.ring.WornStack;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Worn items in Curios slots. Only loaded when Curios is present, with no compile dependency on it.
 * Curios 9's {@code curios:item_handler} is not {@link IItemHandlerModifiable}, so we fall back to
 * {@code ICuriosItemHandler#getEquippedCurios()} via {@code CuriosCapability.INVENTORY}.
 */
final class CuriosRing implements WornItems {
	private static final EntityCapability<IItemHandler, Void> ITEM_HANDLER = EntityCapability
			.createVoid(ResourceLocation.fromNamespaceAndPath("curios", "item_handler"), IItemHandler.class);
	private static final EntityCapability<?, Void> INVENTORY;
	private static final Method GET_EQUIPPED;

	static {
		EntityCapability<?, Void> inventory = null;
		Method equipped = null;
		try {
			Class<?> capability = Class.forName("top.theillusivec4.curios.api.CuriosCapability");
			inventory = (EntityCapability<?, Void>) capability.getField("INVENTORY").get(null);
			Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
			equipped = handler.getMethod("getEquippedCurios");
		} catch (ReflectiveOperationException e) {
			AppliedSynapse.LOGGER.warn("Curios inventory capability not available", e);
		}
		INVENTORY = inventory;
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
		IItemHandler handler = player.getCapability(ITEM_HANDLER);
		if (handler instanceof IItemHandlerModifiable modifiable) {
			return modifiable;
		}
		if (INVENTORY == null || GET_EQUIPPED == null) {
			return null;
		}
		Object inventory = player.getCapability(INVENTORY);
		if (inventory == null) {
			return null;
		}
		try {
			return (IItemHandlerModifiable) GET_EQUIPPED.invoke(inventory);
		} catch (ReflectiveOperationException e) {
			return null;
		}
	}

	/** Do not overwrite another item equipped since the ring was read. */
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
