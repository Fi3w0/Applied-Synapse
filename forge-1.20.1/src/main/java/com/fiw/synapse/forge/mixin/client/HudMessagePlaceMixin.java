package com.fiw.synapse.forge.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.fiw.synapse.client.hud.HudRoom;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;

import net.minecraftforge.client.gui.overlay.ForgeGui;

/** The message over the hotbar goes above the visor's panes when too wide to fit between them. Forge draws it itself. */
@Mixin(ForgeGui.class)
public abstract class HudMessagePlaceMixin extends Gui {
	private HudMessagePlaceMixin() {
		super(null, null);
	}

	@ModifyArg(method = "renderRecordOverlay", remap = false, index = 1, at = @At(value = "INVOKE", remap = true,
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"))
	private double synapse$messageOverVisor(double y) {
		int fromBottom = HudRoom.message(getFont().width(overlayMessageString));
		int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		return fromBottom == 0 ? y : Math.min(y, height - fromBottom);
	}
}
