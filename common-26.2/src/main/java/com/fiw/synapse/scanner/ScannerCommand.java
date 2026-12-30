package com.fiw.synapse.scanner;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.census.CensusCommand;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permissions;

import appeng.api.networking.IGrid;

/**
 * {@code /synapse problems <pos>}: the scanner's chat report for the network of the device at
 * {@code pos}, without a scanner and without energy. Operators may name any network; other
 * players need the same access as for linking a scanner.
 */
public final class ScannerCommand {
	public static final String SUBCOMMAND = "problems";

	private ScannerCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal(CensusCommand.ROOT)
				.then(Commands.literal(SUBCOMMAND)
						.then(Commands.argument("pos", BlockPosArgument.blockPos())
								.executes(ctx -> run(ctx.getSource(), BlockPosArgument.getBlockPos(ctx, "pos"))))));
	}

	private static int run(CommandSourceStack source, BlockPos pos) throws CommandSyntaxException {
		if (!FeatureToggleManager.isEnabled(FeatureId.NETWORK_SCANNER)) {
			source.sendFailure(FeatureToggleManager.disabledMessage(FeatureId.NETWORK_SCANNER.id()));
			return 0;
		}
		ServerLevel level = source.getLevel();
		IGrid grid = GridLookup.find(level, pos);
		if (grid == null) {
			source.sendFailure(Component.translatable("command.applied_synapse.problems.not_network",
					pos.getX(), pos.getY(), pos.getZ()));
			return 0;
		}
		if (!source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
				&& !ScannerAccess.canView(source.getPlayerOrException(), grid, ScannerContent.settings.get())) {
			source.sendFailure(Component.translatable("message.applied_synapse.network_scanner.no_access"));
			return 0;
		}
		var scan = ProblemCollector.scan(source.getServer(), new GridLink(level.dimension(), pos), grid,
				ScannerContent.settings.get());
		for (Component line : ScannerReport.lines(scan, level.dimension(), source.getPosition())) {
			source.sendSuccess(() -> line, false);
		}
		return scan.problems().size();
	}
}
