package com.fiw.synapse.clienttest.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.resources.language.ClientLanguage;

@Mixin(ClientLanguage.class)
public interface LanguageAccess {
	@Accessor("storage")
	Map<String, String> synapse$texts();
}
