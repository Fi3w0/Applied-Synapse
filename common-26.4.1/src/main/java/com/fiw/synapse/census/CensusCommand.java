package com.fiw.synapse.census;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.census.CensusReport;
import com.fiw.synapse.core.census.CensusSort;
import com.fiw.synapse.core.census.NetworkEntry;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;

/** Registers {@code /synapse census} for server administrators. */
public final class CensusCommand {
	public static final String ROOT = "synapse";
	public static final String SUBCOMMAND = "census";

	private CensusCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> census = Commands.literal(SUBCOMMAND)
				.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
				.executes(ctx -> run(ctx.getSource(), CensusSort.SIZE, CensusReport.DEFAULT_LIMIT))
				.then(Commands.argument("limit", IntegerArgument.integer(1, CensusReport.MAX_LIMIT))
						.executes(ctx -> run(ctx.getSource(), CensusSort.SIZE,
								IntegerArgument.getInteger(ctx, "limit"))));

		for (CensusSort sort : CensusSort.values()) {
			census.then(Commands.literal(sort.key())
					.executes(ctx -> run(ctx.getSource(), sort, CensusReport.DEFAULT_LIMIT))
					.then(Commands.argument("limit", IntegerArgument.integer(1, CensusReport.MAX_LIMIT))
							.executes(ctx -> run(ctx.getSource(), sort,
									IntegerArgument.getInteger(ctx, "limit")))));
		}

		dispatcher.register(Commands.literal(ROOT).then(census));
	}

	private static int run(CommandSourceStack source, CensusSort sort, int limit) {
		if (!FeatureToggleManager.isEnabled(FeatureId.CENSUS_COMMAND)) {
			source.sendFailure(FeatureToggleManager.disabledMessage(FeatureId.CENSUS_COMMAND.id()));
			return 0;
		}
		CensusReport report;
		try {
			report = CensusCollector.collect(source.getServer(), sort, limit);
		} catch (LinkageError | ClassCastException e) {
			// CensusCollector reads AE2 internals; a changed AE2 build only breaks this command.
			AppliedSynapse.LOGGER.warn("/synapse census cannot read this AE2 build's networks", e);
			source.sendFailure(Component.translatable("command.applied_synapse.census.unavailable"));
			return 0;
		}
		for (Component line : formatReport(report)) {
			source.sendSuccess(() -> line, false);
		}
		return report.totalNetworks();
	}

	/** Formats the chat lines printed by {@code /synapse census}. */
	public static List<Component> formatReport(CensusReport report) {
		if (report.totalNetworks() == 0) {
			return List.of(Component.translatable("command.applied_synapse.census.empty")
					.withStyle(ChatFormatting.YELLOW));
		}
		List<Component> lines = new ArrayList<>(report.entries().size() + 2);
		lines.add(Component.translatable("command.applied_synapse.census.header",
				report.entries().size(), report.totalNetworks(),
				report.totalNodes(), report.totalItemTypes(),
				report.totalBusyCpus(), report.totalCpus(),
				report.sort().key()).withStyle(ChatFormatting.AQUA));
		for (NetworkEntry entry : report.entries()) {
			String busiest = CensusReport.formatBusiest(entry.busiestDevices(), report.timingEnabled());
			lines.add(Component.translatable("command.applied_synapse.census.entry",
					entry.serial(), entry.owner(), entry.dimension(),
					entry.x(), entry.y(), entry.z(),
					entry.nodes(), entry.chunks(), entry.itemTypes(),
					entry.busyCpus(), entry.cpus(), busiest).withStyle(ChatFormatting.GRAY));
		}
		if (!report.timingEnabled()) {
			lines.add(Component.translatable("command.applied_synapse.census.timing_hint")
					.withStyle(ChatFormatting.DARK_GRAY));
		}
		return List.copyOf(lines);
	}
}
