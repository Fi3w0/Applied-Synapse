package com.fiw.synapse.admin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.admin.FeatureToggles;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.LevelResource;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/**
 * Server-side manager for admin feature toggles. Stores a JSON file under
 * {@code <world>/serverconfig/applied_synapse_toggles.json} and applies changes live without a
 * server restart.
 */
public final class FeatureToggleManager {
	private static final String FILE_NAME = "applied_synapse_toggles.json";
	private static final FeatureToggles TOGGLES = new FeatureToggles();
	private static final Map<Object, Runnable> LISTENERS = new WeakHashMap<>();
	@Nullable
	private static Path configFile;
	/** The file holds something the server did not take over: a syntax error or unknown ids. */
	private static boolean unreadContent;

	private FeatureToggleManager() {
	}

	/** Registers a weak-owned listener notified whenever admin toggles change or reload. */
	public static synchronized void onToggleChange(Object owner, Runnable listener) {
		LISTENERS.put(owner, listener);
	}

	public static synchronized void removeToggleListener(Object owner) {
		LISTENERS.remove(owner);
	}

	private static void notifyListeners() {
		List<Runnable> callbacks;
		synchronized (FeatureToggleManager.class) {
			if (LISTENERS.isEmpty()) {
				return;
			}
			callbacks = new ArrayList<>(LISTENERS.values());
		}
		for (Runnable callback : callbacks) {
			callback.run();
		}
	}

	public static void start(MinecraftServer server) {
		configFile = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig").resolve(FILE_NAME);
		reload();
	}

	public static synchronized void stop() {
		configFile = null;
		LISTENERS.clear();
		TOGGLES.resetAllEnabled();
	}

	/**
	 * Reloads the JSON file from disk, creating or filling defaults if missing. A file that
	 * cannot be read is left as it is and changes nothing.
	 */
	public static boolean reload() {
		Path file = configFile;
		if (file == null) {
			return false;
		}
		if (!Files.exists(file)) {
			TOGGLES.resetAllEnabled();
			boolean ok = save();
			notifyListeners();
			return ok;
		}
		try {
			String text = Files.readString(file, StandardCharsets.UTF_8);
			List<String> unknown = TOGGLES.loadJson(text);
			unreadContent = !unknown.isEmpty();
			if (unknown.isEmpty()) {
				save();
			} else {
				// Left in the file so the admin can see and fix the typo; saving would drop them.
				AppliedSynapse.LOGGER.warn("Unknown admin feature toggles in {}, ignored: {}", file, unknown);
			}
			notifyListeners();
			return true;
		} catch (IOException | IllegalArgumentException e) {
			unreadContent = true;
			AppliedSynapse.LOGGER.error("Could not load admin feature toggles from {}", file, e);
			return false;
		}
	}

	public static boolean save() {
		Path file = configFile;
		if (file == null) {
			return true;
		}
		try {
			Files.createDirectories(file.getParent());
			keepUnreadContent(file);
			Path tmp = file.resolveSibling(FILE_NAME + ".tmp");
			Files.writeString(tmp, TOGGLES.toJson(), StandardCharsets.UTF_8);
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			return true;
		} catch (IOException e) {
			try {
				Files.writeString(file, TOGGLES.toJson(), StandardCharsets.UTF_8);
				return true;
			} catch (IOException fallback) {
				AppliedSynapse.LOGGER.error("Could not save admin feature toggles to {}", file, fallback);
				return false;
			}
		}
	}

	/** A command must not wipe what an admin wrote and the server could not read: it moves to a backup. */
	private static void keepUnreadContent(Path file) throws IOException {
		if (unreadContent && Files.exists(file)) {
			Path backup = file.resolveSibling(FILE_NAME + ".bak");
			Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
			AppliedSynapse.LOGGER.warn("Kept the admin feature toggles that could not be read in {}", backup);
		}
		unreadContent = false;
	}

	public static boolean hasAnyDisabled() {
		return TOGGLES.hasAnyDisabled();
	}

	/** Goes up whenever a toggle may have changed, for answers remembered from the old state. */
	public static int version() {
		return TOGGLES.version();
	}

	public static boolean isEnabled(FeatureId feature) {
		return !TOGGLES.hasAnyDisabled() || TOGGLES.isEnabled(feature.id());
	}

	public static boolean isEnabled(String featureId) {
		return !TOGGLES.hasAnyDisabled() || TOGGLES.isEnabled(featureId);
	}

	public static boolean setEnabled(String featureId, boolean enabled) {
		if (!TOGGLES.setEnabled(featureId, enabled)) {
			return false;
		}
		save();
		notifyListeners();
		return true;
	}

	public static List<String> disabled() {
		return TOGGLES.disabled();
	}

	public static int totalCount() {
		return FeatureId.values().length;
	}

	public static boolean isItemEnabled(Item item) {
		if (!TOGGLES.hasAnyDisabled()) {
			return true;
		}
		ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
		return !AppliedSynapse.MOD_ID.equals(key.getNamespace()) || TOGGLES.isEnabled(key.getPath());
	}

	/** False for an item an admin switched off, which nothing may craft. */
	public static boolean mayCraft(AEKey what) {
		return !(what instanceof AEItemKey item) || isItemEnabled(item.getItem());
	}

	public static boolean isBlockEnabled(Block block) {
		if (!TOGGLES.hasAnyDisabled()) {
			return true;
		}
		ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
		return !AppliedSynapse.MOD_ID.equals(key.getNamespace()) || TOGGLES.isEnabled(key.getPath());
	}

	public static boolean isStackEnabled(ItemStack stack) {
		return stack.isEmpty() || isItemEnabled(stack.getItem());
	}

	public static Component disabledMessage(String featureId) {
		return Component.translatable("message.applied_synapse.admin.disabled", featureName(featureId));
	}

	public static Component disabledItemMessage(Item item) {
		return disabledMessage(BuiltInRegistries.ITEM.getKey(item).getPath());
	}

	public static Component disabledBlockMessage(Block block) {
		return disabledMessage(BuiltInRegistries.BLOCK.getKey(block).getPath());
	}

	/** What a player knows a feature by: the name of its item, or its own when it has none. */
	private static Component featureName(String id) {
		return BuiltInRegistries.ITEM.getOptional(AppliedSynapse.id(id)).map(item -> new ItemStack(item).getHoverName())
				.orElseGet(() -> Component.translatable("feature.applied_synapse." + id));
	}
}
