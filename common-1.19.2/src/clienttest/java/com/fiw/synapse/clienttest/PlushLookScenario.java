package com.fiw.synapse.clienttest;

import com.fiw.synapse.plush.Fi3w0PlushBlock;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.plush.PufferfishPlushBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Close-up photos of the Fi3w0 figure and the Pufferfish Plush for judging their looks: the resting and the puffed
 * state, each from the front and at three quarters, with the HUD hidden. The puffed one is
 * set directly, so it stays puffed for the photo. A vanilla pufferfish, small and fully
 * puffed, is photographed the same way next to it for comparison; it is spawned just before
 * its photos because a pufferfish deflates on its own after a few seconds.
 */
final class PlushLookScenario implements ClientScenario {
	private static final BlockPos SMALL = new BlockPos(0, 101, 0);
	private static final BlockPos FIGURE = new BlockPos(3, 101, 0);
	private static final BlockPos FIGURE_BACK = new BlockPos(3, 101, 4);
	private static final BlockPos PUFFED = new BlockPos(6, 101, 0);
	private static final BlockPos FISH_SMALL = new BlockPos(0, 101, 6);
	private static final BlockPos FISH_PUFFED = new BlockPos(6, 101, 6);

	@Override
	public String name() {
		return "plush_look";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(PlushLookScenario::build);
		try (var camera = new LookCamera(test)) {
			test.waitServer("plushes placed", server -> server.overworld().getBlockState(PUFFED)
					.getValue(PufferfishPlushBlock.PUFFED));
			shoot(camera, SMALL, 0.2, 1.9, "small");
			shoot(camera, PUFFED, 0.42, 1.95, "puffed");
			shoot(camera, FIGURE, 0.5, 1.95, "figure");
			int visor = ScannerScenario.colour(test, "plush_look-figure_front", 0.45, 0.475) >> 8 & 0xFF;
			test.check(visor >= 235, "the visor does not glow, its green is " + visor);
			shoot(camera, FIGURE_BACK, 0.5, 1.95, "figure_back");
			test.onServer(server -> spawnFish(server, FISH_SMALL, 0));
			shoot(camera, FISH_SMALL, 0.15, 1.1, "vanilla_small");
			test.onServer(server -> spawnFish(server, FISH_PUFFED, 2));
			shoot(camera, FISH_PUFFED, 0.42, 1.95, "vanilla_puffed");
		}
	}

	private static void shoot(LookCamera camera, BlockPos pos, double centreY, double distance, String tag) {
		Vec3 centre = new Vec3(pos.getX() + 0.5, pos.getY() + centreY, pos.getZ() + 0.5);
		camera.shoot(centre.add(0, 0.15 * distance, distance), centre, tag + "_front");
		double d = distance * 0.72;
		camera.shoot(centre.add(d, 0.45 * distance, d), centre, tag + "_three_quarter");
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(SMALL.offset(-4, -1, -4), FISH_PUFFED.offset(4, -1, 4))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		var plush = PlushContent.pufferfishPlush.get().defaultBlockState()
				.setValue(PufferfishPlushBlock.FACING, Direction.SOUTH);
		level.setBlockAndUpdate(SMALL, plush);
		level.setBlockAndUpdate(PUFFED, plush.setValue(PufferfishPlushBlock.PUFFED, true));
		var figure = PlushContent.fi3w0Plush.get().defaultBlockState();
		level.setBlockAndUpdate(FIGURE, figure.setValue(Fi3w0PlushBlock.FACING, Direction.SOUTH));
		level.setBlockAndUpdate(FIGURE_BACK, figure.setValue(Fi3w0PlushBlock.FACING, Direction.NORTH));
		PartRig.player(server).setGameMode(GameType.SPECTATOR);
	}

	/** A still, unhurt vanilla pufferfish facing south like the plushes, at the given puff state. */
	private static void spawnFish(MinecraftServer server, BlockPos pos, int puff) {
		ServerLevel level = server.overworld();
		Pufferfish fish = EntityType.PUFFERFISH.create(level);
		if (fish == null) {
			throw new IllegalStateException("could not create a pufferfish");
		}
		fish.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
		fish.setYBodyRot(0.0F);
		fish.setYHeadRot(0.0F);
		fish.setNoAi(true);
		fish.setNoGravity(true);
		fish.setInvulnerable(true);
		fish.setPuffState(puff);
		level.addFreshEntity(fish);
	}
}
