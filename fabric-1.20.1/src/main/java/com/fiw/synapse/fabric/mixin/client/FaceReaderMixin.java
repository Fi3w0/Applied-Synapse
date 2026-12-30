package com.fiw.synapse.fabric.mixin.client;

import java.lang.reflect.Type;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.fabric.client.model.GlowingFace;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.renderer.block.model.BlockElementFace;

/** Reads the light of one face from a model file. */
@Mixin(BlockElementFace.Deserializer.class)
abstract class FaceReaderMixin {
	@ModifyReturnValue(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/renderer/block/model/BlockElementFace;",
			at = @At("RETURN"))
	private BlockElementFace synapse$light(BlockElementFace face, JsonElement json, Type type, JsonDeserializationContext context) {
		((GlowingFace) face).synapse$setLight(GlowingFace.read(json.getAsJsonObject()));
		return face;
	}
}
