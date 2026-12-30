package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.plush.Fi3w0PlushBlock;
import com.fiw.synapse.plush.PlushContent;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Clicks the Fi3w0 plush on the server and films the pixels that reach the client, by day and by night. */
final class PlushBurstScenario implements ClientScenario {
	private static final BlockPos PLUSH = new BlockPos(0, 101, 0);

	@Override
	public String name() {
		return "plush_burst";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> {
			var level = server.overworld();
			for (BlockPos pos : BlockPos.betweenClosed(PLUSH.offset(-5, -1, -5), PLUSH.offset(5, -1, 5))) {
				level.setBlockAndUpdate(pos, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
			}
			level.setBlockAndUpdate(PLUSH, PlushContent.fi3w0Plush.get().defaultBlockState()
					.setValue(Fi3w0PlushBlock.FACING, Direction.SOUTH));
			PartRig.player(server).setGameMode(GameType.SPECTATOR);
		});
		try (var camera = new LookCamera(test)) {
			camera.look(new Vec3(1.5, 102.5, 2.6), new Vec3(0.5, 101.85, 0.5));
			for (String time : new String[] { "noon", "midnight" }) {
				CyberHudScenario.command(test, "time set " + time);
				test.waitTicks(20);
				test.waitClient("no pixels before the click", () -> pixels() == 0);
				click(test);
				test.waitClient("pixels", () -> pixels() > 0);
				PageClipsScenario.film(test, "burst_" + time, 18);
				test.waitClient("pixels gone", () -> pixels() == 0);
			}
			ring(test, camera);
		}
	}

	/** Eight figures in a ring, each placed to look away from the middle. */
	private static void ring(TestClient test, LookCamera camera) {
		test.onServer(server -> {
			var level = server.overworld();
			var figure = PlushContent.fi3w0Plush.get().defaultBlockState();
			level.setBlockAndUpdate(PLUSH, Blocks.AIR.defaultBlockState());
			for (int turn = 0; turn < 8; turn++) {
				double angle = Math.toRadians(turn * 45);
				BlockPos pos = PLUSH.offset((int) Math.round(-Math.sin(angle) * 2), 0, (int) Math.round(Math.cos(angle) * 2));
				level.setBlockAndUpdate(pos, figure.setValue(Fi3w0PlushBlock.FACING, Direction.from2DDataValue(turn / 2))
						.setValue(Fi3w0PlushBlock.DIAGONAL, turn % 2 == 1));
			}
		});
		CyberHudScenario.command(test, "time set noon");
		test.waitTicks(20);
		camera.shoot(new Vec3(0.5, 106.2, 3.6), new Vec3(0.5, 101.2, 0.6), "ring");
		camera.shoot(new Vec3(3.2, 102.4, 4.4), new Vec3(1.6, 101.4, 1.6), "diagonal");
	}

	private static void click(TestClient test) {
		test.onServer(server -> {
			var level = server.overworld();
			level.getBlockState(PLUSH).useWithoutItem(level, PartRig.player(server),
					new BlockHitResult(Vec3.atCenterOf(PLUSH), Direction.SOUTH, PLUSH, false));
		});
	}

	/** The engine tells its counts as text only, one for each kind behind its letter. */
	private static int pixels() {
		int sum = 0;
		for (String number : Minecraft.getInstance().particleEngine.countParticles().split("\\D+")) {
			sum += number.isEmpty() ? 0 : Integer.parseInt(number);
		}
		return sum;
	}
}
