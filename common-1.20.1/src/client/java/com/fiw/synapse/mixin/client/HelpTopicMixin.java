package com.fiw.synapse.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.resources.ResourceLocation;

import appeng.client.gui.AEBaseScreen;

/** AE2 15 looks for the help page of every screen among its own pages. Ours name theirs in full. */
@Mixin(AEBaseScreen.class)
abstract class HelpTopicMixin {
	@WrapOperation(remap = false, method = "getHelpTopic",
			require = 0, at = @At(value = "INVOKE", remap = true,
					target = "Lappeng/core/AppEng;makeId(Ljava/lang/String;)Lnet/minecraft/resources/ResourceLocation;"))
	private ResourceLocation applied_synapse$ownPage(String page, Operation<ResourceLocation> original) {
		return page.indexOf(':') >= 0 ? new ResourceLocation(page) : original.call(page);
	}
}
