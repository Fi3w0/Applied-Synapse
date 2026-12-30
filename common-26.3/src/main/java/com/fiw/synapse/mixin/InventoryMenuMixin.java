package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingEquipSlot;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Adds the ME Ring's slot after the vanilla slots of the player's inventory menu, and
 * shift-click in and out of it. NeoForge has no event or API for an extra inventory slot.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin extends AbstractContainerMenu {
	private InventoryMenuMixin() {
		super(null, 0);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void synapse$addRingSlot(Inventory inventory, boolean active, Player owner, CallbackInfo callback) {
		addSlot(new RingEquipSlot(owner));
	}

	/** Out of the ring slot into the inventory; a ring from the inventory into the empty slot. */
	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void synapse$moveRing(Player player, int index, CallbackInfoReturnable<ItemStack> callback) {
		int ring = 0;
		while (ring < slots.size() && !RingEquipSlot.is(slots.get(ring))) {
			ring++;
		}
		if (ring == slots.size()) {
			return;
		}
		Slot from = slots.get(index);
		ItemStack stack = from.getItem();
		boolean out = index == ring;
		if (stack.isEmpty() || !out && (index < InventoryMenu.INV_SLOT_START || !MeRingItem.isRing(stack)
				|| slots.get(ring).hasItem())) {
			return;
		}
		ItemStack clicked = stack.copy();
		if (!moveItemStackTo(stack, out ? InventoryMenu.INV_SLOT_START : ring,
				out ? InventoryMenu.USE_ROW_SLOT_END : ring + 1, false)) {
			callback.setReturnValue(ItemStack.EMPTY);
			return;
		}
		if (stack.isEmpty()) {
			from.setByPlayer(ItemStack.EMPTY, clicked);
		} else {
			from.setChanged();
		}
		from.onTake(player, stack);
		callback.setReturnValue(clicked);
	}
}
