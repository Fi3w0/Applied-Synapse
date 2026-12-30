package com.fiw.synapse.clienttest;

import java.util.Map;

import com.fiw.synapse.clienttest.mixin.LanguageAccess;

import net.minecraft.locale.Language;

/** Every text of the language the game is in. */
final class LanguageTexts {
	static Map<String, String> all() {
		return ((LanguageAccess) Language.getInstance()).synapse$texts();
	}

	private LanguageTexts() {
	}
}
