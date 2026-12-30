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
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;
import net.minecraftforge.items.IItemHandlerModifiable;

/**
 * Worn items in Curios 5 slots (Forge 1.19.2). Only loaded when Curios is present, with no compile
 * dependency on it.
 */
final class CuriosRing implements WornItems {
	private static final Method GET_HELPER;
	private static final Method GET_EQUIPPED;

	static {
		Method helper = null;
		Method equipped = null;
		try {
			helper = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosHelper");
			equipped = Class.forName("top.theillusivec4.curios.api.type.util.ICuriosHelper")
					.getMethod("getEquippedCurios", LivingEntity.class);
		} catch (ReflectiveOperationException e) {
			AppliedSynapse.LOGGER.warn("Curios inventory API not available", e);
		}
		GET_HELPER = helper;
		GET_EQUIPPED = equipped;
	}

	/** Players have a ring slot only when a mod asks for one: this Curios does not read slots from data files. */
	static void askForSlot(InterModEnqueueEvent event) {
		try {
			Class<?> presets = Class.forName("top.theillusivec4.curios.api.SlotTypePreset");
			Object builder = presets.getMethod("getMessageBuilder").invoke(presets.getField("RING").get(null));
			Object message = builder.getClass().getMethod("build").invoke(builder);
			InterModComms.sendTo(AppliedSynapse.MOD_ID, "curios", "register_type", () -> message);
		} catch (ReflectiveOperationException e) {
			AppliedSynapse.LOGGER.warn("Curios gave no ring slot", e);
		}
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
		if (GET_HELPER == null || GET_EQUIPPED == null) {
			return null;
		}
		try {
			var slots = (LazyOptional<?>) GET_EQUIPPED.invoke(GET_HELPER.invoke(null), player);
			return (IItemHandlerModifiable) slots.resolve().orElse(null);
		} catch (ReflectiveOperationException e) {
			return null;
		}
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
