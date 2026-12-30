package com.fiw.synapse.neoforge.clienttest;

import java.util.Set;

import net.minecraft.world.phys.Vec3;

/** A still camera for pictures of blocks: no hud, a narrow view, and the player's eye where it is told. */
final class LookCamera implements AutoCloseable {
	private static final int FOV = 40;

	private final TestClient test;
	private int fov;
	private double effects;

	LookCamera(TestClient test) {
		this.test = test;
		test.client(() -> {
			var options = test.minecraft.options;
			options.hideGui = true;
			fov = options.fov().get();
			options.fov().set(FOV);
			// Spectator flight widens the view; keep the lens fixed.
			effects = options.fovEffectScale().get();
			options.fovEffectScale().set(0.0);
		});
	}

	/** Puts the eye at {@code eye}, turned and pitched onto {@code target}, and waits for the chunks. */
	void look(Vec3 eye, Vec3 target) {
		Vec3 way = target.subtract(eye);
		float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
		float pitch = (float) Math.toDegrees(Math.atan2(-way.y, way.horizontalDistance()));
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.teleportTo(server.overworld(), eye.x, eye.y - player.getEyeHeight(), eye.z, Set.of(), yaw, pitch,
					true);
		});
		test.waitTicks(15);
	}

	void shoot(Vec3 eye, Vec3 target, String name) {
		look(eye, target);
		test.screenshot(name);
	}

	@Override
	public void close() {
		test.client(() -> {
			var options = test.minecraft.options;
			options.hideGui = false;
			options.fov().set(fov);
			options.fovEffectScale().set(effects);
		});
	}
}
