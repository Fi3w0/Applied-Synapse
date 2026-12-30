package com.fiw.synapse.scanner;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemList;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;

/**
 * Runs a held scanner: every scan interval while a linked scanner is in either hand, and once
 * on right click for the chat report. Each scan takes its energy from the scanner.
 */
public final class ScannerRun {
	private ScannerRun() {
	}

	/** Called every server tick for every player by the loader. */
	public static void tick(ServerPlayer player) {
		if (!FeatureToggleManager.isEnabled(FeatureId.NETWORK_SCANNER)) {
			return;
		}
		ScannerSettings settings = ScannerContent.settings.get();
		if (player.level().getGameTime() % settings.scanTicks() != 0) {
			return;
		}
		ItemStack stack = heldScanner(player);
		if (stack == null) {
			return;
		}
		ProblemCollector.Scan scan = scan(player, stack, settings);
		List<ProblemBox> boxes = scan == null ? List.of() : outlines(player, scan, settings);
		send(player, new ScannerOutlinesPayload(settings.scanTicks() * 2 + 10, boxes));
	}

	/** Right click in the air: one scan and its chat report. */
	public static void report(ServerPlayer player, ItemStack stack) {
		ProblemCollector.Scan scan = scan(player, stack, ScannerContent.settings.get());
		if (scan == null) {
			return;
		}
		for (Component line : ScannerReport.lines(scan, player.level().dimension(), player.position())) {
			player.sendSystemMessage(line);
		}
	}

	/**
	 * One scan of the scanner's network, or null after telling the player why not: no link, the
	 * network is not reachable, no access, or not enough energy.
	 */
	@Nullable
	public static ProblemCollector.Scan scan(ServerPlayer player, ItemStack stack, ScannerSettings settings) {
		if (!FeatureToggleManager.isEnabled(FeatureId.NETWORK_SCANNER)) {
			player.displayClientMessage(FeatureToggleManager.disabledMessage(FeatureId.NETWORK_SCANNER.id()), true);
			return null;
		}
		GridLink link = stack.get(ScannerContent.link.get());
		if (link == null) {
			warn(player, "message.applied_synapse.network_scanner.unlinked");
			return null;
		}
		IGrid grid = resolve(player, link);
		if (grid == null) {
			warn(player, "message.applied_synapse.network_scanner.unreachable");
			return null;
		}
		if (!ScannerAccess.canView(player, grid, settings)) {
			warn(player, "message.applied_synapse.network_scanner.no_access");
			return null;
		}
		if (!player.getAbilities().instabuild && !takeEnergy(stack, settings.energyPerScan())) {
			warn(player, "message.applied_synapse.network_scanner.no_energy");
			return null;
		}
		return ProblemCollector.scan(player.level().getServer(), link, grid, settings);
	}

	static List<ProblemBox> outlines(ServerPlayer player, ProblemCollector.Scan scan, ScannerSettings settings) {
		// Several problems of one kind in one block are one outline.
		var here = scan.problems().stream().filter(p -> p.dimension().equals(player.level().dimension()))
				.map(Problem::box).distinct().toList();
		var pos = player.position();
		return ProblemList.nearest(here, box -> box, pos.x, pos.y, pos.z, settings.range(),
				Math.min(settings.maxOutlines(), ScannerOutlinesPayload.MAX_BOXES));
	}

	@Nullable
	private static IGrid resolve(ServerPlayer player, GridLink link) {
		ServerLevel level = player.level().getServer().getLevel(link.dimension());
		return level == null ? null : GridLookup.find(level, link.pos());
	}

	private static boolean takeEnergy(ItemStack stack, double amount) {
		if (!(stack.getItem() instanceof NetworkScannerItem item)) {
			return false;
		}
		if (item.extractAEPower(stack, amount, Actionable.SIMULATE) < amount - 0.001) {
			return false;
		}
		item.extractAEPower(stack, amount, Actionable.MODULATE);
		return true;
	}

	@Nullable
	private static ItemStack heldScanner(ServerPlayer player) {
		ItemStack main = player.getMainHandItem();
		if (main.getItem() instanceof NetworkScannerItem) {
			return main;
		}
		ItemStack off = player.getOffhandItem();
		return off.getItem() instanceof NetworkScannerItem ? off : null;
	}

	private static void warn(ServerPlayer player, String key) {
		player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW), true);
	}

	static void send(ServerPlayer player, ScannerOutlinesPayload payload) {
		player.connection.send(new ClientboundCustomPayloadPacket(payload));
	}
}
