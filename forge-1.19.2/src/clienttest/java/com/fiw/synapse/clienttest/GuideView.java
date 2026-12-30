package com.fiw.synapse.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

import appeng.client.guidebook.compiler.TagCompilers;
import appeng.client.guidebook.Guide;
import appeng.client.guidebook.PageAnchor;
import appeng.client.guidebook.compiler.ParsedGuidePage;
import appeng.client.guidebook.document.LytRect;
import appeng.client.guidebook.screen.GuideScreen;
import appeng.client.guidebook.screen.GuideScrollbar;
import appeng.core.AppEngClient;

/** AE2's guide as the tests use it: part of AE2 itself. */
final class GuideView {
	private static Guide guide() {
		return (Guide) read(AppEngClient.class, AppEngClient.instance(), "guidePages");
	}

	@SuppressWarnings("unchecked")
	static List<ResourceLocation> pages() {
		return List.copyOf(((Map<ResourceLocation, ParsedGuidePage>) read(Guide.class, guide(), "pages")).keySet());
	}

	/** This guide knows no languages: told by the file whose text the page has. */
	static String language(ResourceLocation page) {
		String text = (String) read(ParsedGuidePage.class, guide().getParsedPage(page), "source");
		return text.equals(file(page, "_es_es/")) ? "es_es" : text.equals(file(page, "")) ? "en_us" : "unknown";
	}

	/** What a player would see as an error on the page: tags AE2 does not know, dead links and missing pictures. */
	static List<String> problems(ResourceLocation page) {
		String text = (String) read(ParsedGuidePage.class, guide().getParsedPage(page), "source");
		List<String> found = new java.util.ArrayList<>();
		java.util.regex.Pattern.compile("<([A-Z][A-Za-z]*)").matcher(text).results().map(tag -> tag.group(1))
				.filter(tag -> !tag.equals("ItemIcon") && TagCompilers.get(tag) == null)
				.forEach(tag -> found.add("unknown tag " + tag));
		java.util.regex.Pattern.compile("]\\(([a-z0-9_:/.-]+)\\)").matcher(text).results().map(link -> link.group(1))
				.forEach(link -> {
					var target = link.contains(":") ? new ResourceLocation(link)
							: new ResourceLocation(page.getNamespace(), link);
					boolean there = link.endsWith(".md") ? pages().contains(target)
							: Minecraft.getInstance().getResourceManager().getResource(
									new ResourceLocation(target.getNamespace(), "ae2guide/" + target.getPath())).isPresent();
					if (!there) {
						found.add("dead link " + link);
					}
				});
		return found;
	}

	private static String file(ResourceLocation page, String folder) {
		var at = new ResourceLocation(page.getNamespace(), "ae2guide/" + folder + page.getPath());
		try (var in = Minecraft.getInstance().getResourceManager().open(at)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static void open(Minecraft minecraft, ResourceLocation page) {
		// Escape would lead back through every page opened before.
		minecraft.setScreen(null);
		minecraft.setScreen(GuideScreen.openNew(guide(), PageAnchor.page(page)));
	}

	/** The page this screen shows, or null for another screen. */
	@Nullable
	static ResourceLocation page(@Nullable Screen screen) {
		return screen instanceof GuideScreen shown ? shown.getCurrentPageId() : null;
	}

	/** Goes to this many screens from the top, a few lines less so nothing falls between. False at the end. */
	static boolean scroll(Screen screen, int screens) {
		var scrollbar = (GuideScrollbar) read(GuideScreen.class, screen, "scrollbar");
		int before = scrollbar.getScrollAmount();
		try {
			var viewport = GuideScreen.class.getDeclaredMethod("getDocumentViewport");
			viewport.setAccessible(true);
			scrollbar.setScrollAmount(screens * (((LytRect) viewport.invoke(screen)).height() - 24));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return scrollbar.getScrollAmount() > before;
	}

	private static Object read(Class<?> owner, Object from, String name) {
		try {
			var field = owner.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(from);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private GuideView() {
	}
}
