package com.fiw.synapse.fabric.mixin.client;

import java.util.List;
import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.fiw.synapse.fabric.client.WrappedTooltips;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/** Forge wraps every tooltip to the window, Fabric none. */
@Mixin(GuiGraphics.class)
abstract class TooltipWrapMixin {
	@ModifyVariable(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;II)V",
			at = @At("HEAD"), argsOnly = true)
	private List<Component> synapse$item(List<Component> lines, Font font, List<Component> same,
			Optional<TooltipComponent> image, int mouseX, int mouseY) {
		return WrappedTooltips.wrap(font, lines, mouseX);
	}

	@ModifyVariable(method = "renderComponentTooltip", at = @At("HEAD"), argsOnly = true)
	private List<Component> synapse$lines(List<Component> lines, Font font, List<Component> same, int mouseX,
			int mouseY) {
		return WrappedTooltips.wrap(font, lines, mouseX);
	}
}
