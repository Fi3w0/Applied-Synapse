package com.fiw.synapse.fabric.mixin.client;

import java.lang.reflect.Type;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.fabric.client.model.GlowingFace;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.renderer.block.model.BlockElement;

/** Reads the light of a whole element, for the faces that set none of their own. */
@Mixin(BlockElement.Deserializer.class)
abstract class ElementReaderMixin {
	@ModifyReturnValue(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/renderer/block/model/BlockElement;",
			at = @At("RETURN"))
	private BlockElement synapse$light(BlockElement element, JsonElement json, Type type, JsonDeserializationContext context) {
		int light = GlowingFace.read(json.getAsJsonObject());
		if (light != 0) {
			element.faces.values().stream().map(face -> (GlowingFace) face).filter(face -> face.synapse$light() == 0)
					.forEach(face -> face.synapse$setLight(light));
		}
		return element;
	}
}
