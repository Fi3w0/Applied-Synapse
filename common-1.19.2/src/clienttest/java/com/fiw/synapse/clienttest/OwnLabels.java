package com.fiw.synapse.clienttest;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.google.gson.JsonParser;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;

/**
 * What the mod's own labels must never do in any language: end in an ellipsis because their
 * place is too narrow, or show as a raw lang key. Names of items and players may be cut.
 */
final class OwnLabels {
	private static final String ELLIPSIS = "\u2026";
	/** Shorter pieces match too much to blame a label. */
	private static final int MIN_PIECE = 4;
	private static final Pattern RAW_KEY = Pattern.compile("[a-z_]+(\\.[a-z0-9_]+)*\\.applied_synapse(\\.[a-z0-9_]+)+");
	private static final Map<String, List<String>> LABELS = new HashMap<>();

	/** What is wrong with a drawn line, or null. */
	@Nullable
	static String fault(String drawn) {
		if (RAW_KEY.matcher(drawn).find()) {
			return "is a raw lang key";
		}
		if (!drawn.endsWith(ELLIPSIS)) {
			return null;
		}
		String piece = drawn.substring(0, drawn.length() - 1).strip().toLowerCase(Locale.ROOT);
		boolean own = piece.length() >= MIN_PIECE
				&& labels().stream().anyMatch(label -> label.contains(piece) && !label.endsWith(piece));
		return own ? "is a label of ours cut short" : null;
	}

	/** The texts of our screens and HUD in the language of the run, up to their first argument. */
	private static List<String> labels() {
		return LABELS.computeIfAbsent(Minecraft.getInstance().getLanguageManager().getSelected().getCode(), OwnLabels::read);
	}

	private static List<String> read(String language) {
		List<String> labels = new ArrayList<>();
		try (var in = OwnLabels.class.getResourceAsStream("/assets/applied_synapse/lang/" + language + ".json")) {
			if (in == null) {
				// As in the game: a language we do not have shows our labels in English, beside AE2's own.
				return read("en_us");
			}
			var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (var entry : json.entrySet()) {
				if (entry.getKey().matches("(block|gui|container|hud|ring|tooltip)\\..*")) {
					String text = entry.getValue().getAsString();
					int argument = text.indexOf('%');
					labels.add((argument < 0 ? text : text.substring(0, argument)).toLowerCase(Locale.ROOT));
				}
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		return labels;
	}

	private OwnLabels() {
	}
}
