package com.fiw.synapse.pylon;

import java.util.List;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.ring.PylonSettings;
import com.fiw.synapse.machine.NetworkBlockEntity;
import com.fiw.synapse.security.NetworkGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;

/**
 * The pylon on the network. Every {@link PylonSettings#INTERVAL} ticks it charges the items of
 * each player in range. It needs no channel. With no Security Station on the network, every
 * player counts as trusted.
 */
public final class ChargingPylonBlockEntity extends NetworkBlockEntity implements IGridTickable {
	private static long entityQueries;
	private AABB cachedArea;
	private int cachedRange = Integer.MIN_VALUE;
	private double idlePower = PylonContent.settings.get().idlePower();

	/** Number of level player/entity queries performed by {@link #chargeNearby} (for tests). */
	public static long entityQueryCount() {
		return entityQueries;
	}

	public ChargingPylonBlockEntity(BlockPos pos, BlockState state) {
		super(PylonContent.blockEntity.get(), pos, state, PylonContent.settings.get().idlePower());
		node().addService(IGridTickable.class, this);
	}

	@Override
	public TickingRequest getTickingRequest(IGridNode gridNode) {
		return new TickingRequest(PylonSettings.INTERVAL, PylonSettings.INTERVAL, false, true);
	}

	@Override
	public TickRateModulation tickingRequest(IGridNode gridNode, int ticksSinceLastCall) {
		double wanted = PylonContent.settings.get().idlePower();
		if (wanted != idlePower) {
			idlePower = wanted;
			node().setIdlePowerUsage(wanted);
		}
		chargeNearby(ticksSinceLastCall);
		return TickRateModulation.SAME;
	}

	/** Charges the players in range. Returns the AE moved. */
	public double chargeNearby(int ticks) {
		if (level == null || !node().isActive() || !FeatureToggleManager.isEnabled(FeatureId.CHARGING_PYLON)) {
			return 0;
		}
		if (level instanceof ServerLevel serverLevel) {
			List<ServerPlayer> players = serverLevel.players();
			if (players.isEmpty()) {
				return 0;
			}
			entityQueries++;
			return charge(players, ticks);
		}
		entityQueries++;
		AABB box = area();
		return charge(level.getEntitiesOfClass(Player.class, box, p -> !p.isSpectator() && box.intersects(p.getBoundingBox())),
				ticks);
	}

	/** Charges those of the given players that are in range. Returns the AE moved. */
	public double charge(List<? extends Player> players, int ticks) {
		if (players.isEmpty() || !FeatureToggleManager.isEnabled(FeatureId.CHARGING_PYLON)) {
			return 0;
		}
		IGrid grid = activeGrid();
		if (grid == null) {
			return 0;
		}
		PylonSettings settings = PylonContent.settings.get();
		NetworkGuard guard = NetworkGuard.of(grid);
		AABB box = area();
		double moved = 0;
		for (Player player : players) {
			if (!player.isSpectator() && box.intersects(player.getBoundingBox())
					&& (guard == null || guard.mayUse(player.getUUID()))) {
				moved += PylonCharger.charge(player, grid.getEnergyService(), settings, ticks);
			}
		}
		return moved;
	}

	private AABB area() {
		int range = PylonContent.settings.get().range();
		if (cachedArea == null || cachedRange != range) {
			cachedRange = range;
			cachedArea = new AABB(worldPosition).inflate(range);
		}
		return cachedArea;
	}
}
