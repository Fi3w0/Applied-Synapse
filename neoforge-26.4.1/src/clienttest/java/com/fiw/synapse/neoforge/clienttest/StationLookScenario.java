package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.security.SecurityContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/**
 * Photos of the Security Station block and the Community Terminal: both together in a small AE2
 * corner, then a close-up of each, with the HUD hidden.
 */
final class StationLookScenario implements ClientScenario {
	private static final BlockPos STATION = new BlockPos(0, 101, 0);
	private static final BlockPos TERMINAL = new BlockPos(2, 101, 0);

	@Override
	public String name() {
		return "station_look";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(StationLookScenario::build);
		try (var camera = new LookCamera(test)) {
			test.waitTicks(60);
			shoot(camera, 1.5, 101.5, 0.6, 4.2, 0.55, "wide");
			shoot(camera, 0.5, 101.45, 0.5, 2.1, 0.5, "station");
			shoot(camera, 2.5, 101.5, 0.9, 1.4, 0.3, "terminal");
		}
	}

	/** Look at (cx, cy, cz) from the front right, {@code distance} away. */
	private static void shoot(LookCamera camera, double cx, double cy, double cz, double distance, double side,
			String name) {
		camera.shoot(new Vec3(cx + distance * side, cy + 0.4 * distance, cz + distance * 0.87), new Vec3(cx, cy, cz),
				name);
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(STATION.offset(-6, -1, -6), STATION.offset(8, -1, 6))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		for (int x = -2; x <= 4; x++) {
			level.setBlockAndUpdate(STATION.offset(x, 0, -2), (x % 2 == 0 ? AEBlocks.DRIVE : AEBlocks.CONTROLLER)
					.block().defaultBlockState());
		}
		level.setBlockAndUpdate(STATION.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(STATION, SecurityContent.block.get().defaultBlockState());
		level.setBlockAndUpdate(TERMINAL.east(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		PartHelper.setPart(level, TERMINAL, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		PartHelper.setPart(level, TERMINAL, Direction.SOUTH, null, (IPartItem<?>) CommunityContent.item.get());
		PartRig.player(server).setGameMode(GameType.SPECTATOR);
	}
}
