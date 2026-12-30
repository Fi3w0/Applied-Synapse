package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.core.StockSettings;
import com.fiw.synapse.stock.StockContent;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;

import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;

/** The Config button of the mod list: every setting has a name that fits and an explanation, and a change counts. */
final class ConfigScreenScenario implements ClientScenario {
	/** NeoForge cuts a longer name. */
	private static final int NAME_WIDTH = Button.DEFAULT_WIDTH;

	@Override
	public String name() {
		return "config_screen";
	}

	@Override
	public void run(TestClient test) {
		String wrong = test.client(() -> String.join("; ", unnamed(test)));
		test.check(wrong.isEmpty(), wrong);

		var mod = ModList.get().getModContainerById(AppliedSynapse.MOD_ID).orElseThrow();
		var factory = IConfigScreenFactory.getForMod(mod.getModInfo());
		test.check(factory.isPresent(), "the mod list has no Config button for this mod");
		try {
			Screen files = test.client(() -> {
				Screen screen = factory.get().createScreen(mod, null);
				test.minecraft.gui.setScreen(screen);
				return screen;
			});
			test.waitTicks(5);
			test.screenshot("files");

			// The client file is listed first, then the server's.
			press(test, 0);
			test.screenshot("client");
			press(test, 0);
			test.screenshot("hud");
			boolean before = test.client(() -> HudSettings.current.get().popups());
			press(test, 1);
			test.waitClient("popups changed", () -> HudSettings.current.get().popups() != before);
			back(test, files);

			press(test, 1);
			test.screenshot("server");
			press(test, 0);
			test.screenshot("stock_keeper");
			EditBox margin = test.client(() -> widgets(test.minecraft.gui.screen()).filter(EditBox.class::isInstance)
					.map(EditBox.class::cast)
					.filter(box -> box.getValue().equals("" + StockSettings.DEFAULT.margin())).findFirst().orElseThrow());
			test.client(() -> margin.setValue("77"));
			test.waitServer("a margin of 77", server -> StockContent.settings.get().margin() == 77);
			back(test, files);
		} finally {
			test.client(() -> {
				ModConfigs.getModConfigs(AppliedSynapse.MOD_ID).forEach(config -> reset((ModConfigSpec) config.getSpec()));
				test.minecraft.gui.setScreen(null);
			});
		}
	}

	private static List<String> unnamed(TestClient test) {
		List<String> wrong = new ArrayList<>();
		for (var config : ModConfigs.getModConfigs(AppliedSynapse.MOD_ID)) {
			var spec = (ModConfigSpec) config.getSpec();
			spec.getValues().valueMap().forEach((section, values) -> {
				name(test, section, spec.getLevelTranslationKey(List.of(section)), "...", wrong);
				((UnmodifiableConfig) values).valueMap().forEach((name, value) -> {
					String key = ((ConfigValue<?>) value).getSpec().getTranslationKey();
					name(test, section + "." + name, key, "", wrong);
					String comment = ((ConfigValue<?>) value).getSpec().getComment().replace('\n', ' ');
					if (key != null && !net.minecraft.locale.Language.getInstance().has(key + ".tooltip")) {
						wrong.add(section + "." + name + " has no explanation");
					} else if (test.minecraft.getLanguageManager().getSelected().equals("en_us")
							&& !comment.startsWith(I18n.get(key + ".tooltip"))) {
						wrong.add(section + "." + name + " is explained in another way in the file");
					}
				});
			});
		}
		return wrong;
	}

	private static void name(TestClient test, String what, String key, String end, List<String> wrong) {
		if (key == null || !net.minecraft.locale.Language.getInstance().has(key)) {
			wrong.add(what + " has no name (" + key + ")");
		} else if (test.minecraft.font.width(I18n.get(key) + end) > NAME_WIDTH) {
			wrong.add(what + ": \"" + I18n.get(key) + "\" does not fit");
		}
	}

	/** Clicks the button on a line of the list. */
	private static void press(TestClient test, int line) {
		int[] at = test.client(() -> {
			AbstractWidget button = widgets(test.minecraft.gui.screen()).filter(widget -> widget instanceof AbstractWidget
					&& !(widget instanceof ContainerEventHandler) && !(widget instanceof StringWidget))
					.map(AbstractWidget.class::cast).skip(line).findFirst().orElseThrow();
			test.check(button.active, "line " + line + " is locked");
			return new int[] { button.getX() + button.getWidth() / 2, button.getY() + button.getHeight() / 2 };
		});
		test.input.clickAt(at[0], at[1]);
		test.waitTicks(5);
	}

	private static Stream<GuiEventListener> widgets(GuiEventListener widget) {
		return widget instanceof ContainerEventHandler box
				? Stream.concat(Stream.of(widget), box.children().stream().flatMap(ConfigScreenScenario::widgets))
				: Stream.of(widget);
	}

	/** Escape saves and goes up one screen. */
	private static void back(TestClient test, Screen files) {
		for (int i = 0; i < 2; i++) {
			test.input.key(InputConstants.KEY_ESCAPE);
			test.waitTicks(3);
		}
		test.waitClient("the list of files again", () -> test.minecraft.gui.screen() == files);
	}

	private static void reset(ModConfigSpec spec) {
		reset(spec.getValues());
		spec.save();
	}

	@SuppressWarnings("unchecked")
	private static void reset(UnmodifiableConfig section) {
		section.valueMap().values().forEach(value -> {
			if (value instanceof UnmodifiableConfig inner) {
				reset(inner);
			} else {
				((ConfigValue<Object>) value).set(((ConfigValue<Object>) value).getDefault());
			}
		});
	}
}
