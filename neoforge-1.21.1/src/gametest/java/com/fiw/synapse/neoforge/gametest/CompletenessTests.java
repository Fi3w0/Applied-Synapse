package com.fiw.synapse.neoforge.gametest;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;

import net.neoforged.fml.ModList;

import appeng.api.parts.IPartItem;

/**
 * Every registered item of the mod is complete: a name, an item model whose models and textures exist, a
 * loaded recipe that makes it, a loot table for blocks, and a guide page. Reads the real resources on the
 * classpath, so a missing file anywhere fails the test.
 */
final class CompletenessTests {
	/** Items with no recipe on purpose: creative only, or made by the Stock Keeper itself. */
	private static final Set<String> NO_RECIPE = Set.of("creative_energy_card", "decompression_pattern");
	/** Items with no guide page on purpose: never in a player's hands. */
	private static final Set<String> NO_GUIDE = Set.of("decompression_pattern");
	private static final Pattern MODEL_REF = Pattern.compile("^(applied_synapse|ae2):(block|item|part)/[a-z0-9_/]+$");
	private static final Pattern RECIPE_FOR = Pattern.compile("<RecipeFor id=\"applied_synapse:([a-z0-9_]+)\"");
	private static final Pattern GUIDE_ID = Pattern.compile("applied_synapse:([a-z0-9_]+)");

	private CompletenessTests() {
	}

	static void everyItemIsComplete(GameTestHelper helper) {
		List<String> problems = new ArrayList<>();
		JsonObject lang = json("assets/applied_synapse/lang/en_us.json");
		JsonObject esLang = json("assets/applied_synapse/lang/es_es.json");
		Set<String> shownRecipes = new HashSet<>();
		List<String> enPages = list("assets/applied_synapse/ae2guide");
		Set<String> guideItems = guideItemIds(enPages, problems, shownRecipes);
		var server = helper.getLevel().getServer();
		int items = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
			if (!id.getNamespace().equals(AppliedSynapse.MOD_ID)) {
				continue;
			}
			items++;
			String name = id.getPath();
			if (lang == null || !lang.has(item.getDescriptionId())) {
				problems.add(name + ": no en_us lang entry " + item.getDescriptionId());
			}
			if (esLang == null || !esLang.has(item.getDescriptionId())) {
				problems.add(name + ": no es_es lang entry " + item.getDescriptionId());
			}
			checkItemModel(name, problems);
			if (!NO_RECIPE.contains(name)) {
				checkRecipe(server.getRecipeManager().byKey(id).isPresent(),
						name, shownRecipes, problems);
			}
			if (item instanceof BlockItem blockItem) {
				ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(blockItem.getBlock());
				if (resource("assets/" + blockId.getNamespace() + "/blockstates/" + blockId.getPath() + ".json") == null) {
					problems.add(name + ": no blockstate file");
				} else {
					checkModels("assets/applied_synapse/blockstates/" + blockId.getPath() + ".json", name, problems);
				}
				var table = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
						blockId.withPrefix("blocks/")));
				if (table == LootTable.EMPTY) {
					problems.add(name + ": no loot table");
				}
			}
			if (item instanceof IPartItem<?> part) {
				var layers = part.createPart().getStaticModels().getModels();
				if (layers.isEmpty()) {
					problems.add(name + ": no cable part model");
				}
				for (var layer : layers) {
					checkModel(layer.toString(), name, problems, new HashSet<>());
				}
			}
			if (!NO_GUIDE.contains(name) && !guideItems.contains(name)) {
				problems.add(name + ": on no guide page (item_ids)");
			}
		}
		for (String folder : List.of("item", "part", "block")) {
			for (String file : list("assets/applied_synapse/models/" + folder)) {
				if (file.endsWith(".json")) {
					checkModel("applied_synapse:" + folder + "/" + file.substring(0, file.length() - 5),
							file, problems, new HashSet<>());
				}
			}
		}
		for (String side : List.of("harvesting_plane", "harvesting_plane_on", "ae2:part/plane_sides",
				"ae2:part/transition_plane_back")) {
			checkTexture(side.contains(":") ? side : "applied_synapse:part/" + side, "plane", side, problems);
		}
		CompletenessChecks.checkFeatureIdsAndCreativeTab(helper, problems);
		CompletenessChecks.checkGuideParity(enPages, problems);
		CompletenessChecks.checkScreenHelpTopics(new HashSet<>(enPages), problems);
		if (items < 36) {
			problems.add("only " + items + " items registered, expected at least 36");
		}
		helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
		helper.succeed();
	}

	/** Every recipe is unlocked in the recipe book by an advancement, as AE2 does for all of its own. */
	static void everyRecipeUnlocks(GameTestHelper helper) {
		List<String> problems = new ArrayList<>();
		var server = helper.getLevel().getServer();
		Set<ResourceLocation> unlocked = new HashSet<>();
		for (var advancement : server.getAdvancements().getAllAdvancements()) {
			unlocked.addAll(advancement.value().rewards().recipes());
		}
		int recipes = 0;
		for (var recipe : server.getRecipeManager().getRecipes()) {
			if (!recipe.id().getNamespace().equals(AppliedSynapse.MOD_ID) || recipe.value().isSpecial()) {
				continue;
			}
			recipes++;
			if (!unlocked.contains(recipe.id())) {
				problems.add(recipe.id().getPath());
			}
		}
		helper.assertTrue(recipes > 30, "only " + recipes + " recipes loaded");
		helper.assertTrue(problems.isEmpty(), "never unlocked: " + String.join(", ", problems));
		helper.succeed();
	}

	private static void checkRecipe(boolean loaded, String name, Set<String> shown, List<String> problems) {
		JsonObject recipe = json("data/applied_synapse/recipe/" + name + ".json");
		if (!loaded || recipe == null) {
			problems.add(name + ": no loaded recipe");
			return;
		}
		JsonObject result = recipe.getAsJsonObject("result");
		if (result == null && recipe.get("type").getAsString().startsWith(AppliedSynapse.MOD_ID + ":")) {
			return; // our own special recipe (the Encrypted Storage Cell), covered by its own tests
		}
		String output = result == null || !result.has("id") ? "" : result.get("id").getAsString();
		if (!output.equals(AppliedSynapse.MOD_ID + ":" + name)) {
			problems.add(name + ": recipe makes " + output);
		}
		if (!shown.contains(name)) {
			problems.add(name + ": no <RecipeFor> on any guide page");
		}
	}

	private static void checkItemModel(String name, List<String> problems) {
		checkModel("applied_synapse:item/" + name, name, problems, new HashSet<>());
	}

	/** Follows every model id in a definition file down to its parents and textures. */
	private static void checkModels(String definition, String owner, List<String> problems) {
		JsonElement root = jsonElement(definition);
		Set<String> refs = new HashSet<>();
		Set<String> textures = new HashSet<>();
		collectModelRefs(root, refs, textures);
		if (refs.isEmpty() && textures.isEmpty()) {
			problems.add(owner + ": " + definition + " names no model");
		}
		for (String ref : refs) {
			checkModel(ref, owner, problems, new HashSet<>());
		}
		for (String texture : textures) {
			checkTexture(texture, owner, definition, problems);
		}
	}

	/** AE2's plane model names textures, every other entry names models. */
	private static void collectModelRefs(JsonElement element, Set<String> refs, Set<String> textures) {
		if (element != null && element.isJsonObject() && element.getAsJsonObject().has("type")
				&& element.getAsJsonObject().get("type").getAsString().equals("ae2:plane")) {
			element.getAsJsonObject().entrySet().forEach(entry -> collectModelRefs(entry.getValue(), textures, textures));
			return;
		}
		if (element == null) {
			return;
		}
		if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
			String value = element.getAsString();
			if (MODEL_REF.matcher(value).matches()) {
				refs.add(value);
			}
		} else if (element.isJsonArray()) {
			element.getAsJsonArray().forEach(child -> collectModelRefs(child, refs, textures));
		} else if (element.isJsonObject()) {
			element.getAsJsonObject().entrySet().forEach(entry -> collectModelRefs(entry.getValue(), refs, textures));
		}
	}

	private static void checkModel(String ref, String owner, List<String> problems, Set<String> seen) {
		if (!seen.add(ref)) {
			return;
		}
		String[] split = ref.split(":", 2);
		JsonObject model = json("assets/" + split[0] + "/models/" + split[1] + ".json");
		if (model == null) {
			problems.add(owner + ": missing model " + ref);
			return;
		}
		for (String nested : List.of("children", "base", "perspectives")) {
			if (model.has(nested)) {
				Set<String> refs = new HashSet<>();
				collectModelRefs(model.get(nested), refs, new HashSet<>());
				refs.forEach(child -> checkModel(child, owner, problems, seen));
			}
		}
		if (model.has("parent")) {
			String parent = model.get("parent").getAsString();
			if (MODEL_REF.matcher(parent).matches()) {
				checkModel(parent, owner, problems, seen);
			}
		}
		if (model.has("textures")) {
			for (Map.Entry<String, JsonElement> texture : model.getAsJsonObject("textures").entrySet()) {
				String value = texture.getValue().isJsonPrimitive() ? texture.getValue().getAsString() : "";
				if (value.startsWith("applied_synapse:") || value.startsWith("ae2:")) {
					checkTexture(value, owner, ref, problems);
				}
			}
		}
	}

	private static void checkTexture(String texture, String owner, String in, List<String> problems) {
		String[] split = texture.split(":", 2);
		if (resource("assets/" + split[0] + "/textures/" + split[1] + ".png") == null) {
			problems.add(owner + ": missing texture " + texture + " in " + in);
		}
	}

	/** Item ids listed in the pages' item_ids; fills {@code recipes} with the ids shown by RecipeFor. */
	private static Set<String> guideItemIds(List<String> pages, List<String> problems, Set<String> recipes) {
		Set<String> ids = new HashSet<>();
		if (pages.isEmpty()) {
			problems.add("no guide pages found");
		}
		for (String page : pages) {
			String text = text("assets/applied_synapse/ae2guide/" + page);
			if (text == null || !text.startsWith("---")) {
				continue;
			}
			Matcher recipe = RECIPE_FOR.matcher(text);
			while (recipe.find()) {
				recipes.add(recipe.group(1));
			}
			int end = text.indexOf("\n---", 3);
			String front = end < 0 ? "" : text.substring(0, end);
			int itemIds = front.indexOf("item_ids:");
			if (itemIds < 0) {
				continue;
			}
			Matcher matcher = GUIDE_ID.matcher(front.substring(itemIds));
			while (matcher.find()) {
				ids.add(matcher.group(1));
			}
		}
		return ids;
	}

	private static URL resource(String path) {
		return CompletenessTests.class.getClassLoader().getResource(path);
	}

	static String text(String path) {
		URL url = resource(path);
		if (url == null) {
			return null;
		}
		try (InputStream in = url.openStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			return null;
		}
	}

	private static JsonElement jsonElement(String path) {
		URL url = resource(path);
		if (url == null) {
			return null;
		}
		try (var reader = new InputStreamReader(url.openStream(), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader);
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	static JsonObject json(String path) {
		JsonElement element = jsonElement(path);
		return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
	}

	/** File names directly inside one folder of this mod's jar or build output. */
	static List<String> list(String folder) {
		var dir = ModList.get().getModFileById(AppliedSynapse.MOD_ID).getFile().findResource(folder);
		if (!java.nio.file.Files.isDirectory(dir)) {
			return List.of();
		}
		try (var files = java.nio.file.Files.list(dir)) {
			return files.filter(java.nio.file.Files::isRegularFile).map(path -> path.getFileName().toString()).toList();
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}
}
