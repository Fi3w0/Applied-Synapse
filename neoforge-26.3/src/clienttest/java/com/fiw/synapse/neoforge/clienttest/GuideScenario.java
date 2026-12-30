package com.fiw.synapse.neoforge.clienttest;

import java.lang.reflect.Field;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.core.AppEng;
import guideme.Guide;
import guideme.Guides;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import guideme.compiler.ParsedGuidePage;
import guideme.internal.screen.DocumentScreen;
import guideme.internal.screen.GuideScreen;
import guideme.internal.screen.GuideScrollbar;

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
		Guide guide = test.client(() -> Guides.getById(AppEng.makeId("guide")));
		test.check(guide != null, "AE2 has no guide");
		List<Identifier> pages = test.client(() -> guide.getPages().stream().map(ParsedGuidePage::getId)
				.filter(page -> page.getNamespace().equals(AppliedSynapse.MOD_ID))
				.sorted(Comparator.comparing(Identifier::toString)).toList());
		test.check(pages.size() > 1, "AE2's guide did not pick up our pages");
		for (Identifier page : pages) {
			String loaded = test.client(() -> guide.getParsedPage(page).getLanguage());
			test.check(language.equals(loaded), page + " loaded as " + loaded + ", wanted " + language);
			test.client(() -> GuidesCommon.openGuide(test.minecraft.player, guide.getId(), PageAnchor.page(page)));
			test.waitClient("guide page " + page, () -> test.minecraft.gui.screen() instanceof GuideScreen screen
					&& page.equals(screen.getCurrentPageId()));
			test.waitTicks(10);
			screens(test, language + "-" + page.getPath().replace(".md", ""));
		}
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("guide closed", () -> test.minecraft.gui.screen() == null);
	}

	/** Screenshots the open page, then scrolls one screen at a time until the end. */
	private static void screens(TestClient test, String name) throws Exception {
		Field field = DocumentScreen.class.getDeclaredField("scrollbar");
		field.setAccessible(true);
		for (int index = 0; index < MAX_SCREENS; index++) {
			test.screenshot(name + "-" + index);
			int step = index + 1;
			boolean moved = test.client(() -> {
				var screen = (DocumentScreen) test.minecraft.gui.screen();
				GuideScrollbar scrollbar;
				try {
					scrollbar = (GuideScrollbar) field.get(screen);
				} catch (IllegalAccessException e) {
					throw new IllegalStateException(e);
				}
				int before = scrollbar.getScrollAmount();
				// Overlap a few lines so nothing falls between two screenshots.
				int viewport = screen.getDocumentViewport().height();
				scrollbar.setScrollAmount(step * (viewport - 24));
				return scrollbar.getScrollAmount() > before;
			});
			if (!moved) {
				return;
			}
		}
	}

	/** Switches the game language the way the language screen does and waits for the reload. */
	static void useLanguage(TestClient test, String language) {
		CompletableFuture<Void> reload = test.client(() -> {
			if (language.equals(test.minecraft.getLanguageManager().getSelected())) {
				return CompletableFuture.<Void>completedFuture(null);
			}
			test.minecraft.getLanguageManager().setSelected(language);
			test.minecraft.options.languageCode = language;
			return test.minecraft.reloadResourcePacks();
		});
		test.waitClient("resource reload for " + language, reload::isDone);
		test.waitClient("reload overlay gone", () -> test.minecraft.gui.overlay() == null);
		String ring = test.client(() -> I18n.get("item.applied_synapse.me_ring"));
		test.check(!ring.equals("item.applied_synapse.me_ring"), "lang file not loaded for " + language);
		test.check(language.equals("es_es") == ring.equals("Anillo ME"), "wrong ring name in " + language + ": " + ring);
	}
}
