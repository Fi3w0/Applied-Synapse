package com.fiw.synapse.forge.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.fiw.synapse.client.hud.HudRoom;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.item.ItemStack;

/** The item name goes above the visor's panes when too wide to fit between them. Forge gives its height to vanilla. */
@Mixin(Gui.class)
public abstract class HudItemNamePlaceMixin {
	@Shadow
	protected ItemStack lastToolHighlight;

	@Shadow
	public abstract Font getFont();

	@ModifyConstant(method = "renderSelectedItemName(Lcom/mojang/blaze3d/vertex/PoseStack;)V",
			constant = @Constant(intValue = 59))
	private int synapse$itemNameOverVisor(int fromBottom) {
		return Math.max(fromBottom, HudRoom.itemName(getFont().width(lastToolHighlight.getHoverName())));
	}
}
