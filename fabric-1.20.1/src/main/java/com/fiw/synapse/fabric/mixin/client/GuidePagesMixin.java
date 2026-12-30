package com.fiw.synapse.fabric.mixin.client;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.fabric.client.GuideLanguage;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/** AE2's guide has no languages on this loader and would list the translations as pages of their own. */
@Mixin(targets = "appeng.client.guidebook.Guide$ReloadListener", remap = false)
abstract class GuidePagesMixin {
	@ModifyExpressionValue(method = "prepare(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)Ljava/util/Map;",
			at = @At(value = "INVOKE", remap = true, target = "Lnet/minecraft/server/packs/resources/ResourceManager;listResources(Ljava/lang/String;Ljava/util/function/Predicate;)Ljava/util/Map;"),
			remap = true)
	private Map<ResourceLocation, Resource> synapse$translated(Map<ResourceLocation, Resource> pages) {
		return GuideLanguage.choose(pages);
	}
}
