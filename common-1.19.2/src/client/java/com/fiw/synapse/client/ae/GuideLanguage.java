package com.fiw.synapse.client.ae;

import java.util.HashMap;
import java.util.Map;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/** Our guide pages in the player's language, from the folders GuideME reads on later versions. */
public final class GuideLanguage {
	private static final String FOLDER = "ae2guide/";

	/** The same pages without our translations, which take the place of the English page they belong to. */
	public static Map<ResourceLocation, Resource> choose(Map<ResourceLocation, Resource> pages) {
		String wanted = FOLDER + "_" + Minecraft.getInstance().getLanguageManager().getSelected().getCode() + "/";
		Map<ResourceLocation, Resource> chosen = new HashMap<>(pages);
		pages.forEach((file, page) -> {
			String path = file.getPath();
			if (!file.getNamespace().equals(AppliedSynapse.MOD_ID) || !path.startsWith(FOLDER + "_")) {
				return;
			}
			chosen.remove(file);
			if (path.startsWith(wanted)) {
				chosen.put(AppliedSynapse.id(FOLDER + path.substring(wanted.length())), page);
			}
		});
		return chosen;
	}

	private GuideLanguage() {
	}
}
