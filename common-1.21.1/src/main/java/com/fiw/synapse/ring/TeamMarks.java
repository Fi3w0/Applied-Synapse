package com.fiw.synapse.ring;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.UUID;

import com.fiw.synapse.core.ring.MarkBoard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;

/**
 * Team marks, kept on the server and never saved. Everyone whose worn ring is online on the network
 * a mark was made on sees it. With no Security Station on the network, everyone with access counts
 * as trusted.
 */
public final class TeamMarks {
	/** How far a mark key reaches; past that the mark goes where the player stands. */
	private static final double REACH = 64;
	/** A mark key aimed this close to one of the player's own marks removes it. */
	private static final double REMOVE_DISTANCE = 3;
	private static final MarkBoard<UUID, Spot> BOARD = new MarkBoard<>();

	/**
	 * Where a mark is and which network it is for. AE2 gives a network another grid when it is joined to a
	 * larger one or cut in two, also by a chunk that loads or unloads. So the mark goes by the access point
	 * of the ring that made it, and by the last grid seen there while that is not loaded.
	 */
	public static final class Spot {
		private final GlobalPos at;
		private final GlobalPos accessPoint;
		private WeakReference<IGrid> lastGrid;

		private Spot(GlobalPos at, GlobalPos accessPoint, IGrid grid) {
			this.at = at;
			this.accessPoint = accessPoint;
			lastGrid = new WeakReference<>(grid);
		}

		public GlobalPos at() {
			return at;
		}

		private boolean isOn(IGrid grid, MinecraftServer server) {
			IGrid now = RingLink.grid(server, accessPoint);
			if (now == null) {
				return lastGrid.refersTo(grid);
			}
			if (!lastGrid.refersTo(now)) {
				lastGrid = new WeakReference<>(now);
			}
			return now == grid;
		}
	}

	private TeamMarks() {
	}

	/** Places a mark where the player looks, or removes their own mark there. */
	public static void toggle(RingNetwork network) {
		Player player = network.player();
		MinecraftServer server = player.level().getServer();
		GlobalPos accessPoint = network.ring().stack().get(AEComponents.WIRELESS_LINK_TARGET);
		if (server == null || accessPoint == null) {
			return;
		}
		HitResult hit = player.pick(REACH, 1, false);
		BlockPos pos = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
				? block.getBlockPos()
				: player.blockPosition();
		GlobalPos place = GlobalPos.of(player.level().dimension(), pos);
		boolean removed = BOARD.remove(player.getUUID(), mark -> mark.at().dimension() == place.dimension()
				&& mark.at().pos().closerThan(pos, REMOVE_DISTANCE) && mark.isOn(network.grid(), server));
		if (!removed) {
			BOARD.add(player.getUUID(), player.getName().getString(), new Spot(place, accessPoint, network.grid()),
					player.level().getGameTime(), RingContent.settings.get().markLifetime());
			network.fired();
		}
		player.displayClientMessage(Component.translatable("ring.applied_synapse.mark." + (removed ? "removed" : "placed")), true);
	}

	/** Live marks of a network. */
	public static List<MarkBoard.Mark<UUID, Spot>> of(IGrid grid, MinecraftServer server, long now) {
		return BOARD.live(now).stream().filter(mark -> mark.place().isOn(grid, server)).toList();
	}

	/** The server stopped: the next world a player opens starts without marks. */
	public static void clear() {
		BOARD.clear();
	}
}
