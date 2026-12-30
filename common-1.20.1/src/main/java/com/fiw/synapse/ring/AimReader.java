package com.fiw.synapse.ring;

import com.fiw.synapse.Reach;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.HarvestSettings;
import com.fiw.synapse.crafting.cpu.CpuReader;
import com.fiw.synapse.crafting.cpu.CraftingCpus;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.ring.AimPayload.Kind;
import com.fiw.synapse.scanner.ProblemCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionHost;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;

/** Looks along a ring wearer's view on the server, for the states of the crosshair a client cannot know. */
public final class AimReader {
	private AimReader() {
	}

	/** @param grid the ring's own network, or null while it is offline */
	public static AimPayload read(Player player, @Nullable IGrid grid) {
		if (!(player.level() instanceof ServerLevel level) || player.isSpectator()
				|| !(player.pick(Reach.blocks.applyAsDouble(player), 1, false) instanceof BlockHitResult hit)
				|| hit.getType() != HitResult.Type.BLOCK || !level.isLoaded(hit.getBlockPos())) {
			return AimPayload.NOTHING;
		}
		BlockPos pos = hit.getBlockPos();
		Kind kind = kind(level, hit, grid);
		return kind == Kind.NOTHING ? AimPayload.NOTHING : new AimPayload(pos.immutable(), kind);
	}

	private static Kind kind(ServerLevel level, BlockHitResult hit, @Nullable IGrid grid) {
		if (grid != null && level.getServer() != null
				&& ProblemCollector.hasProblemAt(level.getServer(), grid, level.dimension(), hit.getBlockPos())) {
			return Kind.PROBLEM;
		}
		BlockEntity entity = level.getBlockEntity(hit.getBlockPos());
		if (entity instanceof IInWorldGridNodeHost host) {
			IGridNode node = node(host, hit);
			if (node == null) {
				return Kind.NOTHING;
			}
			if (!node.isPowered()) {
				return Kind.NO_POWER;
			}
			if (!node.meetsChannelRequirements()) {
				return Kind.NO_CHANNEL;
			}
			return runsJob(node.getGrid(), level, hit.getBlockPos()) ? Kind.CRAFTING : Kind.ONLINE;
		}
		return grid != null && tended(level, hit.getBlockPos(), grid) ? Kind.HARVEST : Kind.NOTHING;
	}

	/** Whether the block belongs to a crafting CPU at work, AE2's or an add-on's. */
	private static boolean runsJob(IGrid grid, ServerLevel level, BlockPos pos) {
		for (ICraftingCPU cpu : grid.getCraftingService().getCpus()) {
			CpuReader.Place place = cpu.isBusy() ? CraftingCpus.place(cpu) : null;
			if (place != null && place.level() == level && BoundingBox.fromCorners(place.min(), place.max()).isInside(pos)) {
				return true;
			}
		}
		return false;
	}

	private static boolean tended(ServerLevel level, BlockPos pos, IGrid grid) {
		HarvestSettings settings = FarmingContent.settings.get();
		// The grid sorts machines by their exact class, and the loader registers its own subclass.
		for (Class<?> machine : grid.getMachineClasses()) {
			if (HarvestPlanePart.class.isAssignableFrom(machine)) {
				for (IGridNode node : grid.getMachineNodes(machine)) {
					if (node.isActive() && ((HarvestPlanePart) node.getOwner()).tends(level, pos, settings)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	@Nullable
	private static IGridNode node(IInWorldGridNodeHost host, BlockHitResult hit) {
		if (host instanceof IPartHost parts) {
			IPart part = parts.selectPartWorld(hit.getLocation()).part;
			return part == null ? null : part.getGridNode();
		}
		if (host instanceof IActionHost device && device.getActionableNode() != null) {
			return device.getActionableNode();
		}
		for (Direction side : Direction.values()) {
			IGridNode node = host.getGridNode(side);
			if (node != null) {
				return node;
			}
		}
		return null;
	}
}
