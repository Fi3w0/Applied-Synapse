package com.fiw.synapse.clienttest;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

import appeng.core.AppEng;
import guideme.Guide;
import guideme.Guides;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import guideme.compiler.ParsedGuidePage;
import guideme.internal.screen.DocumentScreen;
import guideme.internal.screen.GuideScreen;
import guideme.internal.screen.GuideScrollbar;

/** AE2's guide as the tests use it: GuideME on Forge. */
final class GuideView {
	private static Guide guide() {
		return Guides.getById(AppEng.makeId("guide"));
	}

	static List<ResourceLocation> pages() {
		return guide().getPages().stream().map(ParsedGuidePage::getId).toList();
	}

	static String language(ResourceLocation page) {
		return guide().getParsedPage(page).getLanguage();
	}

	static void open(Minecraft minecraft, ResourceLocation page) {
		GuidesCommon.openGuide(minecraft.player, guide().getId(), PageAnchor.page(page));
	}

	/** The page this screen shows, or null for another screen. */
	@Nullable
	static ResourceLocation page(@Nullable Screen screen) {
		return screen instanceof GuideScreen shown ? shown.getCurrentPageId() : null;
	}

	/** Goes to this many screens from the top, a few lines less so nothing falls between. False at the end. */
	static boolean scroll(Screen screen, int screens) {
		try {
			var field = DocumentScreen.class.getDeclaredField("scrollbar");
			field.setAccessible(true);
			var scrollbar = (GuideScrollbar) field.get(screen);
			int before = scrollbar.getScrollAmount();
			scrollbar.setScrollAmount(screens * (((DocumentScreen) screen).getDocumentViewport().height() - 24));
			return scrollbar.getScrollAmount() > before;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private GuideView() {
	}
}
