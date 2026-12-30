package com.fiw.synapse.mixin.client;

import com.fiw.synapse.client.compat.Tooltips;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.crafting.queue.QueueableMenu;

import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.core.localization.GuiText;
import appeng.menu.me.crafting.CraftConfirmMenu;

/** Crafting Queue: keeps Start pressable, and says so, when the job would be queued. */
@Mixin(CraftConfirmScreen.class)
abstract class CraftConfirmScreenMixin extends AEBaseScreen<CraftConfirmMenu> {
	@Shadow
	@Final
	private Button start;

	private CraftConfirmScreenMixin(CraftConfirmMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
	}

	@Inject(remap = false, method = "updateBeforeRender", at = @At("TAIL"))
	private void applied_synapse$queueButton(CallbackInfo info) {
		var plan = menu.getPlan();
		boolean queue = plan != null && !plan.isSimulation()
				&& ((QueueableMenu) menu).applied_synapse$queueable();
		if (queue) {
			start.active = true;
			start.setMessage(Component.translatable("gui.applied_synapse.crafting_queue.enqueue"));
			Tooltips.set(start, Tooltip.create(Component.translatable("gui.applied_synapse.crafting_queue.confirm_tip")));
			setTextContent("cpu_status", Component.translatable("gui.applied_synapse.crafting_queue.confirm_status"));
		} else {
			start.setMessage(GuiText.Start.text());
			Tooltips.set(start, null);
		}
	}
}
