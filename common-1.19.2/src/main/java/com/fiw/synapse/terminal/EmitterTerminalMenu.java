package com.fiw.synapse.terminal;

import java.util.List;
import java.util.function.ToIntFunction;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.machine.MenuSnapshot;
import com.fiw.synapse.machine.PartMenu;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import com.fiw.synapse.machine.SynapseMenuBuilder;

/** Server and client container menu for the ME Emitter Terminal. */
public class EmitterTerminalMenu extends PartMenu<EmitterTerminalPart> {
	private static final int SYNC_INTERVAL = 20;

	private final MenuSnapshot<EmitterListPayload> snapshot;

	public EmitterTerminalMenu(MenuType<EmitterTerminalMenu> type, int id, Inventory inventory,
			EmitterTerminalPart host) {
		super(type, id, inventory, host);
		snapshot = new MenuSnapshot<>(inventory.player, SYNC_INTERVAL, new EmitterListPayload(id, false, List.of()),
				this::look);
	}

	public static MenuType<EmitterTerminalMenu> buildType(ResourceLocation id) {
		return SynapseMenuBuilder.create(EmitterTerminalMenu::new, EmitterTerminalPart.class)
				.withMenuTitle(EmitterTerminalPart::getCustomInventoryName)
				.buildUnregistered(id);
	}

	public MenuSnapshot<EmitterListPayload> snapshot() {
		return snapshot;
	}

	private EmitterListPayload look() {
		IGrid grid = activeGrid();
		return new EmitterListPayload(containerId, grid != null, grid == null ? List.of()
				: EmitterCollector.collect(grid).stream().limit(EmitterListPayload.MAX_ENTRIES).toList());
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		snapshot.tick();
	}

	public boolean rename(PartTarget target, String newName) {
		return edit(grid -> EmitterCollector.rename(grid, server(), target, newName) ? 1 : 0) > 0;
	}

	public boolean setThreshold(PartTarget target, long value, long upperValue) {
		return edit(grid -> EmitterCollector.setThreshold(grid, server(), target, value, upperValue) ? 1 : 0) > 0;
	}

	public int bulkSetThreshold(List<PartTarget> targets, long value) {
		return edit(grid -> EmitterCollector.bulkSetThreshold(grid, server(), targets, value));
	}

	/** Server side: runs an edit that counts what it changed, and shows the result at once. */
	private int edit(ToIntFunction<IGrid> change) {
		IGrid grid = activeGrid();
		int changed = grid == null ? 0 : change.applyAsInt(grid);
		if (changed > 0) {
			snapshot.refresh();
		}
		return changed;
	}

	/** The terminal's network, or null on the client and while it is offline. */
	@Nullable
	private IGrid activeGrid() {
		IGridNode node = part.getGridNode();
		return part.getLevel() instanceof ServerLevel && node != null && node.isActive() ? node.getGrid() : null;
	}

	private MinecraftServer server() {
		return part.getLevel().getServer();
	}
}
