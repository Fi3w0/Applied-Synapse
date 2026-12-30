package com.fiw.synapse.admin;

import java.util.List;

import com.fiw.synapse.census.CensusCommand;
import com.fiw.synapse.core.admin.FeatureId;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/**
 * {@code /synapse toggle}: lets server operators inspect, change and reload per-feature switches
 * live without restarting the server.
 */
public final class ToggleCommand {
	public static final String SUBCOMMAND = "toggle";
	private static final SuggestionProvider<CommandSourceStack> FEATURES = (ctx, builder) -> SharedSuggestionProvider
			.suggest(FeatureId.allIds(), builder);

	private ToggleCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		var toggle = Commands.literal(SUBCOMMAND)
				.requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
				.then(Commands.literal("reload").executes(ctx -> reload(ctx.getSource())))
				.then(Commands.literal("get")
						.then(Commands.argument("feature", StringArgumentType.word()).suggests(FEATURES)
								.executes(ctx -> get(ctx.getSource(), StringArgumentType.getString(ctx, "feature")))))
				.then(Commands.literal("set")
						.then(Commands.argument("feature", StringArgumentType.word()).suggests(FEATURES)
								.then(Commands.argument("enabled", BoolArgumentType.bool())
										.executes(ctx -> set(ctx.getSource(),
												StringArgumentType.getString(ctx, "feature"),
												BoolArgumentType.getBool(ctx, "enabled"))))));

		dispatcher.register(Commands.literal(CensusCommand.ROOT).then(toggle));
	}

	private static int list(CommandSourceStack source) {
		List<String> disabled = FeatureToggleManager.disabled();
		if (disabled.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("command.applied_synapse.toggle.all_enabled",
					FeatureToggleManager.totalCount()).withStyle(ChatFormatting.GREEN), false);
			return 1;
		}
		source.sendSuccess(() -> Component.translatable("command.applied_synapse.toggle.disabled_list",
				disabled.size(), FeatureToggleManager.totalCount(), String.join(", ", disabled))
				.withStyle(ChatFormatting.YELLOW), false);
		return disabled.size();
	}

	private static int get(CommandSourceStack source, String feature) {
		if (!FeatureId.isKnown(feature)) {
			source.sendFailure(Component.translatable("command.applied_synapse.toggle.unknown", feature));
			return 0;
		}
		boolean enabled = FeatureToggleManager.isEnabled(feature);
		source.sendSuccess(() -> Component.translatable(
				enabled ? "command.applied_synapse.toggle.state_on" : "command.applied_synapse.toggle.state_off",
				feature), false);
		return enabled ? 1 : 0;
	}

	private static int set(CommandSourceStack source, String feature, boolean enabled) {
		if (!FeatureToggleManager.setEnabled(feature, enabled)) {
			source.sendFailure(Component.translatable("command.applied_synapse.toggle.unknown", feature));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable(
				enabled ? "command.applied_synapse.toggle.set_on" : "command.applied_synapse.toggle.set_off",
				feature), true);
		return 1;
	}

	private static int reload(CommandSourceStack source) {
		if (!FeatureToggleManager.reload()) {
			source.sendFailure(Component.translatable("command.applied_synapse.toggle.reload_failed"));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("command.applied_synapse.toggle.reloaded",
				FeatureToggleManager.disabled().size()), true);
		return 1;
	}
}
