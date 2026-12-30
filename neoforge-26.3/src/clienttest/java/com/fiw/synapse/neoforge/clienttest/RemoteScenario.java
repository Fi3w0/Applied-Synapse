package com.fiw.synapse.neoforge.clienttest;

import com.mojang.blaze3d.platform.InputConstants;

import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingEquipSlot;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/**
 * The ring on a real dedicated server. scripts/clienttest-server starts one and has it give the
 * ring on join; there is no server object here, so everything is checked as the client sees it.
 */
final class RemoteScenario implements ClientScenario {
	private static final String ADDRESS = "localhost:"
			+ Integer.getInteger("applied_synapse.clienttest.port", 25590);

	@Override
	public String name() {
		return "remote";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public boolean ownWorld() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		join(test);
		test.waitClient("the ring in the hotbar", () -> ring(test) >= 0);
		int hotbar = test.client(() -> ring(test));

		test.input.key(InputConstants.KEY_E);
		test.waitClient("the inventory", () -> test.minecraft.gui.screen() instanceof InventoryScreen);
		test.waitTicks(5);
		click(test, 36 + hotbar);
		click(test, slot(test));
		// The server's answer: the ring status it sends to wearers.
		test.waitClient("the ring worn on the server", () -> RingView.status().worn());
		test.input.move(1, 1);
		test.screenshot("worn");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the inventory to close", () -> test.minecraft.gui.screen() == null);

		test.input.key(test.client(() -> RingKeys.OPEN.getKey().getValue()));
		test.waitClient("the ring screen", () -> test.minecraft.gui.screen() instanceof RingScreen);
		test.waitTicks(10);
		test.screenshot("screen");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the ring screen to close", () -> test.minecraft.gui.screen() == null);
		test.waitTicks(100);
		test.screenshot("hud");
	}

	/** Joins the server scripts/clienttest-server started. */
	static void join(TestClient test) {
		test.client(() -> ConnectScreen.startConnecting(new TitleScreen(), test.minecraft,
				ServerAddress.parseString(ADDRESS), new ServerData("test", ADDRESS, ServerData.Type.OTHER), false,
				null));
		test.waitClient("the server", () -> test.minecraft.player != null && test.minecraft.gui.screen() == null);
		test.check(test.client(() -> test.minecraft.getSingleplayerServer() == null), "this is not a remote server");
	}

	private static int ring(TestClient test) {
		for (int i = 0; i < 9; i++) {
			if (MeRingItem.isRing(test.minecraft.player.getInventory().getItem(i))) {
				return i;
			}
		}
		return -1;
	}

	private static int slot(TestClient test) {
		return test.client(() -> test.minecraft.player.inventoryMenu.slots.stream().filter(RingEquipSlot::is)
				.findFirst().orElseThrow().index);
	}

	private static void click(TestClient test, int index) {
		int[] at = test.client(() -> {
			var screen = (InventoryScreen) test.minecraft.gui.screen();
			var slot = screen.getMenu().getSlot(index);
			return new int[] { screen.getLeftPos() + slot.x + 8, screen.getTopPos() + slot.y + 8 };
		});
		test.input.clickAt(at[0], at[1]);
	}
}
