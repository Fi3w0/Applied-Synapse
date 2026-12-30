package com.fiw.synapse.fabric.client.model;

import com.google.gson.JsonObject;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.GsonHelper;

/** The light a model file gives a face, in the form Forge reads. Fabric knows no such setting. */
public interface GlowingFace {
	/** Packed as in a vertex, 0 for none. */
	int synapse$light();

	void synapse$setLight(int light);

	/** The light set in a face of a model file, or in a segment of the ring. */
	static int read(JsonObject json) {
		if (json.has("forge_data")) {
			return LightTexture.pack(GsonHelper.getAsInt(GsonHelper.getAsJsonObject(json, "forge_data"), "block_light"), 0);
		}
		int light = GsonHelper.getAsInt(json, "emissivity", 0);
		return LightTexture.pack(light, light);
	}
}
