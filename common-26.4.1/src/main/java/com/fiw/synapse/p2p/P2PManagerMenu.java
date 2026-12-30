package com.fiw.synapse.p2p;

import java.util.List;
import java.util.function.BiPredicate;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.card.HeldCardMenu;
import com.fiw.synapse.core.p2p.P2PFrequency;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.machine.MenuSnapshot;
import com.fiw.synapse.security.NetworkGuard;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Inventory;

import appeng.api.networking.IGrid;

/** Server and client menu for the P2P Manager Card held in the player's main hand. */
public final class P2PManagerMenu extends HeldCardMenu {
	private static final int SYNC_INTERVAL = 20;

	private final MenuSnapshot<P2PListPayload> snapshot;

	public P2PManagerMenu(int containerId, Inventory inventory) {
		super(P2PContent.managerMenu.get(), containerId, inventory, P2PContent.managerCard, null);
		snapshot = new MenuSnapshot<>(inventory.player, SYNC_INTERVAL,
				new P2PListPayload(containerId, false, true, List.of()), this::look);
	}

	public MenuSnapshot<P2PListPayload> snapshot() {
		return snapshot;
	}

	private P2PListPayload look() {
		P2PCollector.BoundGrid bound = bound();
		return new P2PListPayload(containerId, bound != null, P2PInternals.available(), bound == null ? List.of()
				: P2PCollector.collect(bound.grid()).stream().limit(P2PListPayload.MAX_ENTRIES).toList());
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		snapshot.tick();
	}

	public boolean rename(PartTarget target, String newName) {
		return edit((grid, server) -> P2PCollector.rename(grid, server, target, newName));
	}

	public boolean setOutputFrequency(PartTarget target, short frequency) {
		return edit((grid, server) -> P2PCollector.setOutputFrequency(grid, server, target, frequency));
	}

	public boolean moveInput(PartTarget target, short frequency) {
		return frequency != P2PFrequency.UNBOUND
				&& edit((grid, server) -> P2PCollector.moveInput(grid, server, target, frequency));
	}

	/** Makes the tunnel the input of a frequency nobody uses yet. */
	public boolean newInput(PartTarget target) {
		return edit((grid, server) -> P2PCollector.moveInput(grid, server, target, P2PFrequency.UNBOUND));
	}

	public boolean unbind(PartTarget target) {
		return edit((grid, server) -> P2PCollector.unbind(grid, server, target));
	}

	/** Server side: runs an edit on the card's network, and shows the result at once. */
	private boolean edit(BiPredicate<IGrid, MinecraftServer> change) {
		P2PCollector.BoundGrid bound = bound();
		boolean changed = bound != null && change.test(bound.grid(), bound.level().getServer());
		if (changed) {
			snapshot.refresh();
		}
		return changed;
	}

	/** The network the card is bound to, if it is online and lets this player in. */
	@Nullable
	private P2PCollector.BoundGrid bound() {
		MinecraftServer server = player().level().getServer();
		P2PCollector.BoundGrid bound = server == null ? null
				: P2PCollector.resolveBound(server, P2PManagerCardItem.binding(held()));
		NetworkGuard guard = bound == null ? null : NetworkGuard.of(bound.grid());
		return guard == null || guard.mayUse(player().getUUID()) ? bound : null;
	}
}
