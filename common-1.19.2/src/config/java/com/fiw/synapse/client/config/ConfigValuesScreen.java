package com.fiw.synapse.client.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fiw.synapse.client.compat.Tooltips;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.fiw.synapse.config.ConfigWrites;

import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.ConfigValue;

/** The settings of one section. A change counts and is written to the file at once. */
final class ConfigValuesScreen extends ConfigListScreen {
	private static final int WRONG = 0xFF5555;
	private static final int RIGHT = 0xE0E0E0;

	private final ForgeConfigSpec spec;
	/** Every setting with its value when the page was opened. */
	private final Map<ConfigValue<Object>, Object> before = new LinkedHashMap<>();
	private Button undo;
	private Button reset;

	@SuppressWarnings("unchecked")
	ConfigValuesScreen(Screen parent, Component title, ForgeConfigSpec spec, UnmodifiableConfig section) {
		super(parent, title);
		this.spec = spec;
		section.valueMap().values().forEach(entry -> {
			var value = (ConfigValue<Object>) entry;
			before.put(value, value.get());
		});
	}

	@Override
	List<ConfigList.Row> rows() {
		List<ConfigList.Row> rows = new ArrayList<>();
		for (var value : before.keySet()) {
			ForgeConfigSpec.ValueSpec about = spec.getSpec().get(value.getPath());
			Component name = Component.translatable(about.getTranslationKey());
			Component explanation = Component.empty().append(name.copy().withStyle(ChatFormatting.BOLD)).append("\n\n")
					.append(Component.translatable(about.getTranslationKey() + ".tooltip"));
			if (about.getRange() != null) {
				explanation = explanation.copy().append("\n\n")
						.append(text("range", String.valueOf((Object) about.getRange())).copy().withStyle(ChatFormatting.GRAY));
			}
			rows.add(ConfigList.Row.named(name, explanation, widget(value, name, about)));
		}
		return rows;
	}

	private AbstractWidget widget(ConfigValue<Object> value, Component name, ForgeConfigSpec.ValueSpec about) {
		Object now = value.get();
		int width = ConfigList.WIDGET_WIDTH;
		if (now instanceof Boolean on) {
			return CycleButton.onOffBuilder(on).displayOnlyValue().create(0, 0, width, 20, name,
					(button, picked) -> change(value, picked));
		}
		if (now instanceof Enum<?> one) {
			return CycleButton.<Object>builder(option -> Component.literal(((Enum<?>) option).name()))
					.withValues(List.of((Object[]) one.getDeclaringClass().getEnumConstants())).withInitialValue(one)
					.displayOnlyValue().create(0, 0, width, 20, name, (button, picked) -> change(value, picked));
		}
		EditBox box = new EditBox(font, 0, 0, width, 20, name);
		box.setValue(now.toString());
		box.setResponder(typed -> {
			Object number = number(typed, now instanceof Double);
			boolean fits = number != null && about.test(number);
			box.setTextColor(fits ? RIGHT : WRONG);
			if (fits) {
				change(value, number);
			}
		});
		return box;
	}

	private static Object number(String typed, boolean fraction) {
		try {
			return fraction ? (Object) Double.valueOf(typed.trim()) : (Object) Integer.valueOf(typed.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	@Override
	List<Button> moreButtons() {
		undo = ConfigButtons.of(text("undo"), button -> {
			before.forEach(this::change);
			rebuildWidgets();
		});
		Tooltips.set(undo, Tooltip.create(text("undo.tooltip")));
		reset = ConfigButtons.of(text("reset"), button -> {
			before.keySet().forEach(value -> change(value, value.getDefault()));
			rebuildWidgets();
		});
		Tooltips.set(reset, Tooltip.create(text("reset.tooltip")));
		updateButtons();
		return List.of(undo, reset);
	}

	private void updateButtons() {
		undo.active = before.entrySet().stream().anyMatch(entry -> !entry.getKey().get().equals(entry.getValue()));
		reset.active = before.keySet().stream().anyMatch(value -> !value.get().equals(value.getDefault()));
	}

	private void change(ConfigValue<Object> value, Object to) {
		// The world may close under the page, and its settings with it.
		if (spec.isLoaded() && !value.get().equals(to)) {
			ConfigWrites.change(() -> value.set(to));
			updateButtons();
		}
	}
}
