package com.fiw.synapse.client.ring;

import com.fiw.synapse.mixin.client.ContainerScreenAccessor;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.mixin.client.SlotPositionAccessor;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingEquipSlot;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/**
 * The ring slot on the inventory screens. Their painted backgrounds have no frame where the
 * ring slot is, so vanilla's slot frame is drawn there. The slot opens beside the chestplate
 * while the mouse is on either of them, or carries a ring, and is hidden otherwise.
 */
public final class RingSlotFrame {
	private static final ResourceLocation FRAME = AbstractContainerScreen.INVENTORY_LOCATION;
	/** An outline of the ring, drawn like vanilla's empty armor icons. */
	private static final ResourceLocation EMPTY = AppliedSynapse.id("textures/gui/sprites/container/slot/me_ring.png");
	/** Position on the creative inventory tab: touching the chestplate's slot, as in survival. */
	private static final int CREATIVE_X = 72;
	private static final int CREATIVE_Y = 33;
	/** The chestplate in the inventory menu, and in the creative tab, which keeps its order. */
	private static final int CHESTPLATE = 6;

	private RingSlotFrame() {
	}

	/** After the screen's background, before its slots. */
	public static void draw(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
		if (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen) {
			var place = (ContainerScreenAccessor) screen;
			draw(graphics, ((AbstractContainerScreen<?>) screen).getMenu(), place.synapse$left(), place.synapse$top(),
					mouseX, mouseY);
		}
	}

	private static void draw(GuiGraphics graphics, AbstractContainerMenu menu, int left, int top,
			int mouseX, int mouseY) {
		for (Slot slot : menu.slots) {
			if (RingEquipSlot.is(slot)) {
				boolean open = MeRingItem.isRing(menu.getCarried()) || over(slot, mouseX - left, mouseY - top) && slot.isActive()
						|| over(menu.getSlot(CHESTPLATE), mouseX - left, mouseY - top);
				RingEquipSlot.show(slot, open);
				if (!open) {
					continue;
				}
				graphics.blit(FRAME, left + slot.x - 1, top + slot.y - 1, 7, 7, 18, 18);
				if (!slot.hasItem()) {
					graphics.blit(EMPTY, left + slot.x, top + slot.y, 0, 0, 16, 16, 16, 16);
				}
			}
		}
	}

	/** With the frame around it, so there is no gap between two slots that touch. */
	private static boolean over(Slot slot, int x, int y) {
		return x >= slot.x - 1 && x < slot.x + 17 && y >= slot.y - 1 && y < slot.y + 17;
	}

	/** What goes in the empty slot, and the key that opens the ring. */
	public static void tooltip(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
		if (!(screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen)) {
			return;
		}
		var inventory = (AbstractContainerScreen<?>) screen;
		Slot slot = ((ContainerScreenAccessor) screen).synapse$hoveredSlot();
		if (slot != null && RingEquipSlot.is(slot) && !slot.hasItem() && inventory.getMenu().getCarried().isEmpty()) {
			graphics.renderComponentTooltip(Minecraft.getInstance().font, List.of(
					Component.translatable("item.applied_synapse.me_ring"),
					Component.translatable("item.applied_synapse.me_ring.open_hint",
							RingKeys.OPEN.getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
		}
	}

	/** The creative screen's menu has the ring slot only while its inventory tab is open. */
	public static void placeInCreative(AbstractContainerMenu menu) {
		for (Slot slot : menu.slots) {
			if (RingEquipSlot.is(slot)) {
				SlotPositionAccessor position = (SlotPositionAccessor) slot;
				position.synapse$setX(CREATIVE_X);
				position.synapse$setY(CREATIVE_Y);
			}
		}
	}
}
