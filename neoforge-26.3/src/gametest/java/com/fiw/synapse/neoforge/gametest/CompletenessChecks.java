package com.fiw.synapse.neoforge.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.stock.StockContent;
import com.google.gson.JsonObject;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * Deeper completeness checks paired with {@link CompletenessTests}: creative tab membership,
 * admin toggle coverage, Spanish guide parity, screen help topics, and card isolation from AE2.
 */
final class CompletenessChecks {
	private static final Pattern MD_LINK = Pattern.compile("\\]\\(([a-z0-9_]+\\.md)\\)");
	private static final Pattern RECIPE_FOR = Pattern.compile("<RecipeFor id=\"applied_synapse:([a-z0-9_]+)\"");
	private static final Pattern GUIDE_ID = Pattern.compile("applied_synapse:([a-z0-9_]+)");

	private CompletenessChecks() {
	}

	/** Every player item has a FeatureId and appears in the creative tab; internal items stay hidden. */
	static void checkFeatureIdsAndCreativeTab(GameTestHelper helper, List<String> problems) {
		CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(AppliedSynapse.id("main"));
		if (tab == null) {
			problems.add("creative tab applied_synapse:main not registered");
			return;
		}
		var server = helper.getLevel().getServer();
		tab.buildContents(new CreativeModeTab.ItemDisplayParameters(server.getWorldData().enabledFeatures(), true,
				server.registryAccess()));
		Set<Item> shown = new HashSet<>();
		for (ItemStack stack : tab.getDisplayItems()) {
			shown.add(stack.getItem());
		}
		Item internal = StockContent.patternItem.get();
		if (shown.contains(internal)) {
			problems.add("decompression_pattern should not appear in the creative tab");
		}
		for (Item item : BuiltInRegistries.ITEM) {
			Identifier id = BuiltInRegistries.ITEM.getKey(item);
			if (!AppliedSynapse.MOD_ID.equals(id.getNamespace()) || item == internal) {
				continue;
			}
			String name = id.getPath();
			if (!FeatureId.isKnown(name)) {
				problems.add(name + ": missing FeatureId");
			}
			if (!shown.contains(item)) {
				problems.add(name + ": missing from creative tab");
			}
		}
	}

	/** Every screen style JSON declares a helpTopic pointing to an existing Applied Synapse guide page. */
	static void checkScreenHelpTopics(Set<String> guidePages, List<String> problems) {
		List<String> screens = CompletenessTests.list("assets/ae2/screens/applied_synapse");
		if (screens.isEmpty()) {
			problems.add("no screen style files found");
			return;
		}
		for (String file : screens) {
			if (!file.endsWith(".json")) {
				continue;
			}
			JsonObject style = CompletenessTests.json("assets/ae2/screens/applied_synapse/" + file);
			if (style == null || !style.has("helpTopic") || !style.get("helpTopic").isJsonPrimitive()) {
				problems.add("screen " + file + ": missing helpTopic");
				continue;
			}
			String topic = style.get("helpTopic").getAsString();
			String prefix = AppliedSynapse.MOD_ID + ":";
			if (!topic.startsWith(prefix)) {
				problems.add("screen " + file + ": helpTopic outside mod namespace (" + topic + ")");
				continue;
			}
			String page = topic.substring(prefix.length());
			int anchor = page.indexOf('#');
			if (anchor >= 0) {
				page = page.substring(0, anchor);
			}
			if (!guidePages.contains(page)) {
				problems.add("screen " + file + ": helpTopic page does not exist (" + page + ")");
			}
		}
	}

	/** Spanish guide pages mirror English pages in item_ids, recipes and valid internal links. */
	static void checkGuideParity(List<String> enPages, List<String> problems) {
		Set<String> enSet = new HashSet<>(enPages);
		List<String> esPages = CompletenessTests.list("assets/applied_synapse/ae2guide/_es_es");
		Set<String> esSet = new HashSet<>(esPages);
		for (String page : enPages) {
			if (!page.endsWith(".md")) {
				continue;
			}
			String enText = CompletenessTests.text("assets/applied_synapse/ae2guide/" + page);
			checkLinks(enText, enSet, "en " + page, problems);
			if (!esSet.contains(page)) {
				problems.add("guide _es_es missing " + page);
				continue;
			}
			String esText = CompletenessTests.text("assets/applied_synapse/ae2guide/_es_es/" + page);
			checkLinks(esText, enSet, "es " + page, problems);
			if (!frontmatterIds(enText).equals(frontmatterIds(esText))) {
				problems.add("guide _es_es/" + page + ": item_ids differ from English");
			}
			if (!recipes(enText).equals(recipes(esText))) {
				problems.add("guide _es_es/" + page + ": RecipeFor tags differ from English");
			}
		}
	}

	/** Our cards and modules fit only our own parts/ring, never AE2's buses, planes or terminals. */
	static void cardsAreIsolated(GameTestHelper helper) {
		List<ItemLike> ae2Hosts = List.of(AEParts.IMPORT_BUS, AEParts.EXPORT_BUS, AEParts.STORAGE_BUS,
				AEParts.ANNIHILATION_PLANE, AEItems.WIRELESS_TERMINAL);
		List<Item> busCards = List.of(FilterContent.item.get(), CardContent.regulator.get());
		List<Item> planeCards = List.of(FarmingContent.treeFellerModule.get(),
				FarmingContent.cropHarvesterModule.get(), FarmingContent.replantModule.get(),
				FarmingContent.rangeCard.get());
		List<Item> ringCards = new java.util.ArrayList<>();
		for (RingCard card : RingCard.values()) {
			ringCards.add(RingContent.card(card));
		}
		ringCards.add(RingContent.denseEnergyCard.get());
		ringCards.add(RingContent.singularityEnergyCard.get());
		ringCards.add(RingContent.creativeEnergyCard.get());

		List<String> problems = new java.util.ArrayList<>();
		checkGroup(busCards, BusContent.importBus.get(), ae2Hosts, problems);
		checkGroup(planeCards, FarmingContent.plane.get(), ae2Hosts, problems);
		checkGroup(ringCards, RingContent.ring.get(), ae2Hosts, problems);
		helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
		helper.succeed();
	}

	private static void checkGroup(List<Item> cards, ItemLike ownHost, List<ItemLike> ae2Hosts,
			List<String> problems) {
		for (Item card : cards) {
			String name = BuiltInRegistries.ITEM.getKey(card).getPath();
			if (Upgrades.getMaxInstallable(card, ownHost) <= 0) {
				problems.add(name + ": refused by its own host");
			}
			for (ItemLike ae2 : ae2Hosts) {
				if (Upgrades.getMaxInstallable(card, ae2) > 0) {
					problems.add(name + ": accepted by AE2 host " + ae2.asItem());
				}
			}
		}
	}

	private static void checkLinks(String text, Set<String> knownPages, String owner, List<String> problems) {
		if (text == null) {
			return;
		}
		Matcher matcher = MD_LINK.matcher(text);
		while (matcher.find()) {
			String target = matcher.group(1);
			if (!knownPages.contains(target)) {
				problems.add("guide " + owner + ": broken link " + target);
			}
		}
	}

	private static Set<String> frontmatterIds(String text) {
		Set<String> ids = new HashSet<>();
		if (text == null || !text.startsWith("---")) {
			return ids;
		}
		int end = text.indexOf("\n---", 3);
		String front = end < 0 ? "" : text.substring(0, end);
		int itemIds = front.indexOf("item_ids:");
		if (itemIds < 0) {
			return ids;
		}
		Matcher matcher = GUIDE_ID.matcher(front.substring(itemIds));
		while (matcher.find()) {
			ids.add(matcher.group(1));
		}
		return ids;
	}

	private static Set<String> recipes(String text) {
		Set<String> out = new HashSet<>();
		if (text == null) {
			return out;
		}
		Matcher matcher = RECIPE_FOR.matcher(text);
		while (matcher.find()) {
			out.add(matcher.group(1));
		}
		return out;
	}
}
