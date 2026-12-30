package com.fiw.synapse.clienttest;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;

import org.lwjgl.glfw.GLFW;

/**
 * Opens every page this mod adds to AE2's guidebook in one language, and
 * screenshots each one top to bottom ({@code guide-<lang>-<page>-<n>.png}). Checks that each Spanish page really comes
 * from {@code ae2guide/_es_es/} and switches the game back to English at the end.
 */
final class GuideScenario implements ClientScenario {
	/** A long page stops after this many screens; the tags page needs about six. */
	private static final int MAX_SCREENS = 10;

	private final String name;
	private final String language;

	GuideScenario(String name, String language) {
		this.name = name;
		this.language = language;
	}

	@Override
	public String name() {
		return name;
	}

	@Override
	public void run(TestClient test) throws Exception {
		try {
			useLanguage(test, language);
			readGuide(test, language);
		} finally {
			useLanguage(test, "en_us");
		}
	}

	private static void readGuide(TestClient test, String language) throws Exception {
		List<ResourceLocation> pages = test.client(() -> GuideView.pages().stream()
				.filter(page -> page.getNamespace().equals(AppliedSynapse.MOD_ID))
				.sorted(Comparator.comparing(ResourceLocation::toString)).toList());
		test.check(pages.size() > 1, "AE2's guide did not pick up our pages");
		for (ResourceLocation page : pages) {
			String loaded = test.client(() -> GuideView.language(page));
			test.check(language.equals(loaded), page + " loaded as " + loaded + ", wanted " + language);
			List<String> problems = test.client(() -> GuideView.problems(page));
			test.check(problems.isEmpty(), page + ": " + problems);
			test.client(() -> GuideView.open(test.minecraft, page));
			test.waitClient("guide page " + page, () -> page.equals(GuideView.page(test.minecraft.screen)));
			test.waitTicks(10);
			screens(test, language + "-" + page.getPath().replace(".md", ""));
		}
		test.input.key(GLFW.GLFW_KEY_ESCAPE);
		test.waitClient("guide closed", () -> test.minecraft.screen == null);
	}

	/** Screenshots the open page, then scrolls one screen at a time until the end. */
	private static void screens(TestClient test, String name) throws Exception {
		for (int index = 0; index < MAX_SCREENS; index++) {
			test.screenshot(name + "-" + index);
			int step = index + 1;
			boolean moved = test.client(() -> GuideView.scroll(test.minecraft.screen, step));
			if (!moved) {
				return;
			}
		}
	}

	/** Switches the game language the way the language screen does and waits for the reload. */
	static void useLanguage(TestClient test, String language) {
		CompletableFuture<Void> reload = test.client(() -> {
			if (language.equals(test.minecraft.getLanguageManager().getSelected().getCode())) {
				return CompletableFuture.<Void>completedFuture(null);
			}
			test.minecraft.getLanguageManager().setSelected(
					test.minecraft.getLanguageManager().getLanguage(language));
			test.minecraft.options.languageCode = language;
			return test.minecraft.reloadResourcePacks();
		});
		test.waitClient("resource reload for " + language, reload::isDone);
		test.waitClient("reload overlay gone", () -> test.minecraft.getOverlay() == null);
		String ring = test.client(() -> I18n.get("item.applied_synapse.me_ring"));
		test.check(!ring.equals("item.applied_synapse.me_ring"), "lang file not loaded for " + language);
		test.check(language.equals("es_es") == ring.equals("Anillo ME"), "wrong ring name in " + language + ": " + ring);
	}
}
