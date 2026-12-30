package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.wrench.WrenchContent;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import com.mojang.blaze3d.platform.InputConstants;

/** The Synapse Wrench in both hands, in the hotbar and inventory, seen from the eyes, the front and the back. */
final class WrenchLookScenario implements ClientScenario {
	@Override
	public String name() {
		return "wrench_look";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> {
			for (BlockPos pos : BlockPos.betweenClosed(-4, 99, -4, 4, 99, 6)) {
				server.overworld().setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
			}
			PartRig.lookAt(server, 0.0F);
			var player = PartRig.player(server);
			player.getInventory().setSelectedSlot(0);
			player.getInventory().setItem(0, new ItemStack(WrenchContent.wrench.get()));
		});
		test.waitClient("the wrench in hand", () -> test.minecraft.player.getMainHandItem().is(WrenchContent.wrench.get()));
		test.waitTicks(20);
		test.screenshot("first_person");
		// The gear turns once in four seconds, so these show it at many angles.
		for (int frame = 0; frame < 16; frame++) {
			test.waitTicks(2);
			test.screenshot("spin_" + frame);
		}
		test.client(() -> test.minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		test.waitTicks(10);
		test.screenshot("front");
		test.client(() -> test.minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		test.waitTicks(10);
		test.screenshot("back");
		test.client(() -> test.minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		test.onServer(server -> PartRig.player(server).setItemInHand(InteractionHand.OFF_HAND,
				new ItemStack(WrenchContent.wrench.get())));
		test.waitTicks(20);
		test.screenshot("both_hands");
		test.onServer(server -> PartRig.player(server).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY));
		test.input.key(InputConstants.KEY_E);
		test.waitClient("the inventory", () -> test.minecraft.gui.screen() != null);
		test.waitTicks(5);
		test.screenshot("inventory");
		test.waitTicks(10);
		test.screenshot("inventory_later");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the inventory to close", () -> test.minecraft.gui.screen() == null);
	}
}
