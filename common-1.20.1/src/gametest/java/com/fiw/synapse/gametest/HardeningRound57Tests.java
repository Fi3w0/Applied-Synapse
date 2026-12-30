package com.fiw.synapse.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.KeyRuleFilter;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import appeng.api.stacks.AEItemKey;

/** The guide's tags against the running game, so that a Minecraft or NeoForge update cannot make them wrong unseen. */
final class HardeningRound57Tests {
	private static final String ASSETS = "assets/applied_synapse/";
	private static final Pattern TAG = Pattern.compile("#((?:forge|c|minecraft):[a-z0-9_/]+)(?![a-z0-9_/*])");

	/** What the "Watch out" column and the lists under it say: a tag, items in it, items not in it. */
	private record Claim(String tag, String in, String out) {
	}

	private static final List<Claim> CLAIMS = List.of(
			new Claim(Loader.TAGS + ":ores/iron", "iron_ore deepslate_iron_ore", "raw_iron"),
			new Claim(Loader.TAGS + ":ores", "ancient_debris nether_quartz_ore", ""),
			new Claim(Loader.TAGS + ":raw_materials/iron", "raw_iron", "raw_iron_block"),
			new Claim(Loader.TAGS + ":raw_materials", "raw_copper raw_gold raw_iron", ""),
			new Claim(Loader.TAGS + ":storage_blocks/iron", "iron_block", "raw_iron_block"),
			new Claim(Loader.TAGS + ":storage_blocks/raw_iron", "raw_iron_block", ""),
			new Claim(Loader.TAGS + ":gems", "amethyst_shard prismarine_crystals quartz", ""),
			new Claim(Loader.TAGS + ":dusts", "redstone glowstone_dust prismarine_shard", "gunpowder sugar blaze_powder"),
			new Claim(Loader.TAGS + ":armors", "iron_helmet diamond_boots", "iron_horse_armor"),
			new Claim(Loader.TAGS + ":armors/helmets", "turtle_helmet", "elytra iron_horse_armor"),
			new Claim(Loader.TAGS + ":armors/helmets", "turtle_helmet", ""),
			new Claim(Loader.TAGS + ":armors/chestplates", "iron_chestplate", "elytra"),
			new Claim(Loader.TAGS + ":tools", "iron_pickaxe iron_axe iron_shovel iron_hoe iron_sword bow crossbow trident"
					+ " shield fishing_rod", "shears brush"),
			new Claim(Loader.TAGS + ":seeds", "wheat_seeds beetroot_seeds melon_seeds pumpkin_seeds", "torchflower_seeds"),
			new Claim(Loader.TAGS + ":crops", "wheat carrot potato beetroot nether_wart", "melon pumpkin"),
			new Claim("minecraft:logs", "oak_wood stripped_oak_log crimson_stem", ""),
			new Claim("minecraft:logs_that_burn", "oak_log", "crimson_stem warped_stem"),
			new Claim("minecraft:saplings", "azalea flowering_azalea mangrove_propagule", ""),
			new Claim("minecraft:fishes", "cod cooked_cod pufferfish", "beef"),
			new Claim(Loader.TAGS + ":tools/bows", "bow", "crossbow"));

	private HardeningRound57Tests() {
	}

	/** Every tag the guide and the screens tell players to write is one the game has, with something in it. */
	static void guideTagsExist(GameTestHelper helper) {
		List<String> wrong = new ArrayList<>();
		List<String> files = new ArrayList<>(List.of("lang/en_us.json", "lang/es_es.json"));
		for (String folder : List.of("ae2guide", "ae2guide/_es_es")) {
			CompletenessTests.list(ASSETS + folder).stream().filter(page -> page.endsWith(".md"))
					.forEach(page -> files.add(folder + "/" + page));
		}
		int found = 0;
		for (String file : files) {
			Matcher tag = TAG.matcher(CompletenessTests.text(ASSETS + file));
			while (tag.find()) {
				found++;
				if (empty(new ResourceLocation(tag.group(1)))) {
					wrong.add(file + " names " + tag.group());
				}
			}
		}
		helper.assertTrue(found > 100, "only " + found + " tags read");
		helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
		helper.succeed();
	}

	private static boolean empty(ResourceLocation id) {
		return BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id)).map(items -> items.size() == 0).orElse(true)
				&& BuiltInRegistries.FLUID.getTag(TagKey.create(Registries.FLUID, id)).map(all -> all.size() == 0).orElse(true);
	}

	/** The cheat sheet, asked through a Rule Filter as a player would. */
	static void cheatSheetHoldsWhatItSays(GameTestHelper helper) {
		List<String> wrong = new ArrayList<>();
		for (Claim claim : CLAIMS) {
			var filter = new KeyRuleFilter(new RuleFilter(List.of(Rule.of(RuleKind.TAG, "#" + claim.tag(), true)), false));
			Map.of(claim.in(), true, claim.out() + " ", false).forEach((items, expected) -> {
				for (String item : items.strip().split(" ")) {
					if (item.isEmpty()) {
						continue;
					}
					var found = BuiltInRegistries.ITEM.getOptional(new ResourceLocation(item));
					if (found.isEmpty()) {
						wrong.add("no item " + item);
					} else if (filter.allows(AEItemKey.of(found.get())) != expected) {
						wrong.add("#" + claim.tag() + (expected ? " lacks " : " holds ") + item);
					}
				}
			});
		}
		helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
		helper.succeed();
	}
}
