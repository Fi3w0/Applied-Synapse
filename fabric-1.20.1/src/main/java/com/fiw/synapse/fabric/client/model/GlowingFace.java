package com.fiw.synapse.fabric.client.model;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonObject;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.GsonHelper;

/** The light a model file gives a face, in the form Forge reads. Fabric knows no such setting. */
public interface GlowingFace {
	/** Packed as in a vertex, 0 for none. */
	int synapse$light();

	void synapse$setLight(int light);

	/** The light set in a face or an element of a model file. */
	static int read(@Nullable JsonObject json) {
		if (json == null || !json.has("forge_data")) {
			return 0;
		}
		JsonObject data = GsonHelper.getAsJsonObject(json, "forge_data");
		return LightTexture.pack(GsonHelper.getAsInt(data, "block_light", 0), GsonHelper.getAsInt(data, "sky_light", 0));
	}
}
