package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.scanner.ProblemCollector;
import com.fiw.synapse.scanner.ScannerContent;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.ids.AEComponents;
import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.storage.cells.CellState;

/** Builds what the ME HUD card shows: network status, problem count, supply counts and team marks. */
public final class RingReadout {
	private RingReadout() {
	}

	public static RingStatusPayload.NetworkView network(Player player, ItemStack ring, IGrid grid, RingSupply supply) {
		return network(grid, supply, problemCount(player, ring, grid));
	}

	/** Builds the HUD network view using a precomputed problem count to avoid scanning twice. */
	public static RingStatusPayload.NetworkView network(IGrid grid, RingSupply supply, int problems) {
		int cells = 0;
		int full = 0;
		for (Class<?> machine : grid.getMachineClasses()) {
			if (!IChestOrDrive.class.isAssignableFrom(machine)) {
				continue;
			}
			for (Object host : grid.getActiveMachines(machine)) {
				IChestOrDrive drive = (IChestOrDrive) host;
				for (int slot = 0; slot < drive.getCellCount(); slot++) {
					CellState state = drive.getCellStatus(slot);
					if (state != CellState.ABSENT) {
						cells++;
					}
					if (state == CellState.FULL || state == CellState.TYPES_FULL) {
						full++;
					}
				}
			}
		}
		int busy = 0;
		var cpus = grid.getCraftingService().getCpus();
		for (ICraftingCPU cpu : cpus) {
			if (cpu.isBusy()) {
				busy++;
			}
		}
		var energy = grid.getEnergyService();
		return new RingStatusPayload.NetworkView(energy.getStoredPower(), energy.getMaxStoredPower(), cells, full,
				busy, cpus.size(), problems, supply.food(), supply.arrows(), supply.rockets(), supply.totems());
	}

	private static int problemCount(Player player, ItemStack ring, IGrid grid) {
		if (!(player.level() instanceof ServerLevel level)) {
			return 0;
		}
		GlobalPos target = ring.get(AEComponents.WIRELESS_LINK_TARGET);
		if (target == null) {
			return 0;
		}
		var scan = ProblemCollector.scan(level.getServer(), new GridLink(target.dimension(), target.pos()),
				grid, ScannerContent.settings.get());
		return ProblemCollector.notable(grid, scan).size();
	}

	static List<RingStatusPayload.MarkView> marks(IGrid grid, Player player) {
		if (!FeatureToggleManager.isEnabled(FeatureId.TEAM_MARKS) || !(player.level() instanceof ServerLevel level)) {
			return List.of();
		}
		List<RingStatusPayload.MarkView> views = new ArrayList<>();
		for (var mark : TeamMarks.of(grid, level.getServer(), level.getGameTime())) {
			if (mark.place().at().dimension() == level.dimension()) {
				views.add(new RingStatusPayload.MarkView(mark.ownerName(), mark.place().at().pos()));
			}
		}
		return views;
	}
}
