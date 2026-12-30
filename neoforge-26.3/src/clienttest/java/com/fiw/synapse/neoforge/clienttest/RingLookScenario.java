package com.fiw.synapse.neoforge.clienttest;

import java.util.Set;

import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.neoforge.clienttest.looks.MockKit;
import com.fiw.synapse.neoforge.clienttest.looks.MockPainter;
import com.fiw.synapse.neoforge.clienttest.looks.MockScreen;
import com.fiw.synapse.neoforge.ring.RingAttachments;
import com.fiw.synapse.ring.RingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;

/**
 * Photos of the ME Ring's looks: the icon at 1, 4 and 8 times, held in first person, and held and worn in
 * third person from the front and from the worn hand's side.
 */
final class RingLookScenario implements ClientScenario {
	@Override
	public String name() {
		return "ring_look";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(RingLookScenario::build);
		test.waitClient("the ring worn on the client", () -> test.minecraft.player != null
				&& test.minecraft.player.getData(RingAttachments.LOOK).worn());
		test.client(() -> test.minecraft.gui.setScreen(new MockScreen(new IconSheet())));
		test.waitTicks(10);
		test.screenshot("icon");
		test.client(() -> test.minecraft.gui.setScreen(null));

		int[] fov = new int[1];
		test.client(() -> {
			fov[0] = test.minecraft.options.fov().get();
			test.minecraft.options.fovEffectScale().set(0.0);
		});
		// The hand is hidden with the HUD, so this one keeps the HUD.
		test.waitTicks(10);
		test.screenshot("first_person");
		// A slow swing, so the picture is taken in the middle of it: the arm must follow the ring.
		test.onServer(server -> PartRig.player(server)
				.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 600, 3, false, false)));
		test.waitClient("the slow swing", () -> test.minecraft.player.hasEffect(MobEffects.MINING_FATIGUE));
		test.client(() -> test.minecraft.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false));
		test.screenshot("first_person_swing");
		test.check(test.minecraft.player.isSwinging(), "the swing was over before the picture");
		test.onServer(server -> PartRig.player(server).removeAllEffects());
		mainHand(test, HumanoidArm.LEFT);
		test.waitTicks(10);
		test.screenshot("first_person_left");
		mainHand(test, HumanoidArm.RIGHT);
		hold(test, new ItemStack(HoloContent.block.get()));
		test.screenshot("terminal_first_person");
		hold(test, new ItemStack(RingContent.ring.get()));
		test.client(() -> test.hideHud(true));
		// Other views through an invisible armor stand, so the player is drawn whole.
		int stand = test.server(server -> {
			ArmorStand camera = new ArmorStand(EntityTypes.ARMOR_STAND, server.overworld());
			camera.setInvisible(true);
			camera.setNoGravity(true);
			camera.setPos(0.5, 100, -3);
			server.overworld().addFreshEntity(camera);
			return camera.getId();
		});
		test.waitClient("the camera stand", () -> test.minecraft.level.getEntity(stand) != null);
		test.client(() -> {
			test.minecraft.setCameraEntity(test.minecraft.level.getEntity(stand));
			test.minecraft.options.fov().set(30);
		});
		// The player faces north from (0.5, 100, 0.5): the held ring is in the right hand
		// (east), the worn one on the left hand (west), both about 0.75 above the feet.
		look(test, stand, 0.5, 101.2, -3.0, 0.5, 100.9, 0.5);
		test.screenshot("front");
		look(test, stand, -1.4, 101.1, -1.0, 0.13, 100.75, 0.5);
		test.screenshot("worn_side");
		// FOV cannot go under 30, so close-ups move the camera in. The worn ring is seen from
		// a nearby player's eye height, looking down at the hand as in play.
		look(test, stand, -0.7, 101.45, -0.45, 0.08, 100.65, 0.38);
		test.screenshot("worn_close");
		look(test, stand, 1.75, 100.9, -0.35, 1.0, 100.62, 0.35);
		test.screenshot("held_close");
		// Left-handed players wear it on the other hand.
		mainHand(test, HumanoidArm.LEFT);
		look(test, stand, 0.5, 101.2, -3.0, 0.5, 100.9, 0.5);
		test.screenshot("left_handed_front");
		look(test, stand, 1.7, 101.45, -0.45, 0.92, 100.65, 0.38);
		test.screenshot("left_handed_worn_close");
		mainHand(test, HumanoidArm.RIGHT);
		test.client(() -> {
			test.minecraft.setCameraEntity(test.minecraft.player);
			test.minecraft.options.fov().set(fov[0]);
			test.hideHud(false);
		});
	}

	private static void hold(TestClient test, ItemStack stack) {
		test.onServer(server -> PartRig.player(server).setItemInHand(InteractionHand.MAIN_HAND, stack));
		test.waitTicks(25);
	}

	private static void mainHand(TestClient test, HumanoidArm arm) {
		test.client(() -> {
			test.minecraft.options.mainHand().set(arm);
			test.minecraft.options.broadcastOptions();
		});
		test.waitClient("main hand " + arm, () -> test.minecraft.player.getMainArm() == arm);
	}

	/** Puts the camera stand's eye at (ex, ey, ez), looking at (tx, ty, tz). */
	private static void look(TestClient test, int stand, double ex, double ey, double ez, double tx, double ty,
			double tz) {
		double dx = tx - ex;
		double dz = tz - ez;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) Math.toDegrees(Math.atan2(ey - ty, Math.hypot(dx, dz)));
		test.onServer(server -> {
			var camera = server.overworld().getEntity(stand);
			camera.snapTo(ex, ey - camera.getEyeHeight(), ez, yaw, pitch);
			camera.setYHeadRot(yaw);
		});
		test.waitTicks(15);
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(-6, 99, -6), new BlockPos(6, 99, 6))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		var player = PartRig.player(server);
		player.teleportTo(level, 0.5, 100, 0.5, Set.of(), 180.0F, 0.0F, true);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RingContent.ring.get()));
		RingContent.slot.set(player, new ItemStack(RingContent.ring.get()));
	}

	/** The icon as the game draws it: in a slot at 1x, then 4x and 8x. */
	private static final class IconSheet implements MockPainter {
		@Override
		public String name() {
			return "ring_icon";
		}

		@Override
		public int width() {
			return 236;
		}

		@Override
		public int height() {
			return 150;
		}

		@Override
		public void paint(MockKit k, int x, int y) {
			k.rect(x, y, width(), height(), 0xFFC6C6C6);
			k.frame(x, y, width(), height(), 0xFF373737);
			ItemStack ring = new ItemStack(RingContent.ring.get());
			for (int i = 0; i < 3; i++) {
				int sx = x + 8 + i * 18;
				k.rect(sx, y + 8, 18, 18, 0xFF8B8B8B);
				k.frame(sx, y + 8, 18, 18, 0xFF373737);
			}
			k.item(ring, x + 27, y + 9);
			draw(k, ring, x + 8, y + 40, 4);
			draw(k, ring, x + 92, y + 8, 8);
		}

		private static void draw(MockKit k, ItemStack stack, int x, int y, float scale) {
			k.g.pose().pushMatrix();
			k.g.pose().translate(x, y);
			k.g.pose().scale(scale, scale);
			k.item(stack, 0, 0);
			k.g.pose().popMatrix();
		}
	}
}
