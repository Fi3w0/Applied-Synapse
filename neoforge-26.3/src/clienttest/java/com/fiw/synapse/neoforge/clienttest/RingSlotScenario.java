package com.fiw.synapse.neoforge.clienttest;

import java.lang.reflect.Method;

import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingEquipSlot;

import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * The ring's slot on the survival and creative inventory screens: clicks and shift-clicks,
 * the open key with the ring worn and held, and death with and without keepInventory.
 */
final class RingSlotScenario implements ClientScenario {
	@Override
	public String name() {
		return "ring_slot";
	}

	@Override
	public void run(TestClient test) throws Exception {
		test.onServer(server -> {
			var inventory = PartRig.player(server).getInventory();
			inventory.setItem(0, new ItemStack(Items.STICK));
			inventory.setItem(1, new ItemStack(RingContent.ring.get()));
		});
		test.waitClient("the ring in the hotbar", () -> MeRingItem.isRing(test.minecraft.player.getInventory().getItem(1)));

		openInventory(test);
		int[] slot = ringSlot(test);
		int[] stick = hotbar(test, 0);
		test.input.move(1, 1);
		hidden(test);
		test.screenshot("hidden");
		openSlot(test);
		test.screenshot("empty");

		// The slot refuses anything but a ring.
		test.input.clickAt(stick[0], stick[1]);
		clickRing(test, slot);
		test.check(test.server(server -> worn(server).isEmpty()), "the slot took a stick");
		test.input.clickAt(stick[0], stick[1]);

		shiftClick(test, 37);
		test.waitServer("the ring shift-clicked in", server -> MeRingItem.isRing(worn(server)));
		test.input.move(1, 1);
		hidden(test);
		test.waitClient("ring boot complete", () -> RingView.status().worn() && RingView.bootElapsed() < 0);
		test.screenshot("worn_hidden");
		openSlot(test);
		test.screenshot("worn");
		test.input.move(slot[0], slot[1]);
		test.waitTicks(3);
		test.check(test.client(() -> ringSlotOf(test).isActive()), "the slot closed under the mouse");
		recipeBook(test);
		shiftClick(test, 46);
		test.waitServer("the ring shift-clicked out", server -> worn(server).isEmpty());

		test.waitTicks(10);
		int[] back = ringInHotbar(test);
		test.input.clickAt(back[0], back[1]);
		clickRing(test, slot);
		test.waitServer("the ring clicked in", server -> MeRingItem.isRing(worn(server)));
		close(test);

		openRing(test);
		test.check(test.client(() -> MeRingItem.isRing(((RingScreen) test.minecraft.gui.screen()).getMenu().slots.getFirst()
				.getItem())), "the ring screen does not show the worn ring");
		close(test);

		// Held and not worn: the key wears it.
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.getInventory().clearContent();
			player.getInventory().setItem(player.getInventory().getSelectedSlot(), worn(server).copy());
			RingContent.slot.set(player, ItemStack.EMPTY);
		});
		test.waitClient("the ring in hand", () -> MeRingItem.isRing(test.minecraft.player.getMainHandItem()));
		openRing(test);
		test.waitServer("the held ring worn", server -> MeRingItem.isRing(worn(server))
				&& PartRig.player(server).getMainHandItem().isEmpty());
		test.waitClient("ring boot complete", () -> RingView.status().worn() && RingView.bootElapsed() < 0);
		test.screenshot("held_opened");
		close(test);

		creative(test);
		death(test, true);
		death(test, false);
	}

	/** Beside the inventory, and in a narrow window instead of it. */
	private static void recipeBook(TestClient test) {
		int width = test.client(() -> test.minecraft.getWindow().getWidth());
		int height = test.client(() -> test.minecraft.getWindow().getHeight());
		toggleBook(test);
		test.screenshot("recipe_book");
		SmallWindowScenario.resize(test, 640, 480);
		test.screenshot("recipe_book_narrow");
		SmallWindowScenario.resize(test, width, height);
		toggleBook(test);
	}

	private static void toggleBook(TestClient test) {
		int[] button = test.client(() -> test.minecraft.gui.screen().children().stream().filter(ImageButton.class::isInstance)
				.map(ImageButton.class::cast).map(at -> new int[] { at.getX() + 10, at.getY() + 9 }).findFirst().orElseThrow());
		test.input.clickAt(button[0], button[1]);
		test.input.move(1, 1);
		test.waitTicks(5);
	}

	private static void creative(TestClient test) throws Exception {
		test.onServer(server -> PartRig.player(server).setGameMode(GameType.CREATIVE));
		test.waitClient("creative mode", () -> test.minecraft.player.hasInfiniteMaterials());
		test.input.key(InputConstants.KEY_E);
		test.waitClient("the creative screen", () -> test.minecraft.gui.screen() instanceof CreativeModeInventoryScreen);
		Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
		select.setAccessible(true);
		test.client(() -> {
			try {
				select.invoke(test.minecraft.gui.screen(),
						BuiltInRegistries.CREATIVE_MODE_TAB.getValue(CreativeModeTabs.INVENTORY));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		int[] slot = ringSlot(test);
		test.input.move(1, 1);
		hidden(test);
		openSlot(test);
		test.screenshot("creative");
		clickRing(test, slot);
		test.waitServer("the ring taken out in creative", server -> worn(server).isEmpty());
		test.check(test.client(() -> ringSlotOf(test).isActive()), "the slot closed while a ring is carried");
		test.input.move(1, 1);
		test.screenshot("creative_empty");
		clickRing(test, slot);
		test.waitServer("the ring put back in creative", server -> MeRingItem.isRing(worn(server)));
		close(test);
		test.onServer(server -> PartRig.player(server).setGameMode(GameType.SURVIVAL));
		test.waitClient("survival mode", () -> !test.minecraft.player.hasInfiniteMaterials());
	}

	private static void death(TestClient test, boolean keep) {
		// Looked for in the tick of the death: later the chunk may sleep, or the player pick it up.
		boolean dropped = test.server(server -> {
			server.overworld().getGameRules().set(GameRules.KEEP_INVENTORY, keep, server);
			var player = PartRig.player(server);
			player.kill(player.level());
			return ringOnGround(server);
		});
		test.check(dropped != keep, keep ? "keepInventory dropped the ring" : "the ring did not drop");
		test.waitClient("the death screen", () -> !test.minecraft.player.isAlive() && test.minecraft.gui.screen() != null);
		test.waitTicks(30);
		test.client(() -> {
			test.minecraft.player.respawn();
			test.minecraft.gui.setScreen(null);
		});
		test.waitServer("respawned", server -> PartRig.player(server).isAlive());
		test.waitClient("alive on the client", () -> test.minecraft.player.isAlive() && test.minecraft.gui.screen() == null);
		if (keep) {
			test.check(test.server(server -> MeRingItem.isRing(worn(server))), "keepInventory lost the ring");
			test.waitClient("the ring synced after respawn", () -> test.minecraft.player.inventoryMenu.slots.stream()
					.anyMatch(s -> RingEquipSlot.is(s) && MeRingItem.isRing(s.getItem())));
		} else {
			test.check(test.server(server -> worn(server).isEmpty()), "the ring was kept without keepInventory");
		}
	}

	private static boolean ringOnGround(MinecraftServer server) {
		for (var entity : server.overworld().getAllEntities()) {
			if (entity instanceof ItemEntity item && MeRingItem.isRing(item.getItem())) {
				return true;
			}
		}
		return false;
	}

	private static void openInventory(TestClient test) {
		test.input.key(InputConstants.KEY_E);
		test.waitClient("the inventory", () -> test.minecraft.gui.screen() instanceof InventoryScreen);
		test.waitTicks(3);
	}

	private static void openRing(TestClient test) {
		test.input.key(test.client(() -> RingKeys.OPEN.getKey().getValue()));
		test.waitClient("the ring screen", () -> test.minecraft.gui.screen() instanceof RingScreen);
		test.waitTicks(5);
	}

	private static void close(TestClient test) {
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}

	/** What a shift-click on the inventory slot sends; the injected mouse cannot hold shift down. */
	private static void shiftClick(TestClient test, int slot) {
		test.client(() -> test.minecraft.gameMode.handleContainerInput(test.minecraft.player.inventoryMenu.containerId,
				slot, 0, ContainerInput.QUICK_MOVE, test.minecraft.player));
	}

	private static Slot ringSlotOf(TestClient test) {
		return ((AbstractContainerScreen<?>) test.minecraft.gui.screen()).getMenu().slots.stream().filter(RingEquipSlot::is)
				.findFirst().orElseThrow();
	}

	private static void hidden(TestClient test) {
		test.waitClient("the ring slot hidden", () -> !ringSlotOf(test).isActive());
	}

	/** Points at the chestplate, which opens the slot. */
	private static void openSlot(TestClient test) {
		int[] chest = test.client(() -> {
			var screen = (AbstractContainerScreen<?>) test.minecraft.gui.screen();
			var slot = screen.getMenu().slots.get(6);
			return new int[] { screen.getLeftPos() + slot.x + 8, screen.getTopPos() + slot.y + 8 };
		});
		test.input.move(chest[0], chest[1]);
		test.waitClient("the ring slot open", () -> ringSlotOf(test).isActive());
	}

	private static void clickRing(TestClient test, int[] slot) {
		openSlot(test);
		test.input.clickAt(slot[0], slot[1]);
	}

	private static int[] ringSlot(TestClient test) {
		return test.client(() -> {
			var screen = (AbstractContainerScreen<?>) test.minecraft.gui.screen();
			var slot = screen.getMenu().slots.stream().filter(RingEquipSlot::is).findFirst().orElseThrow();
			return new int[] { screen.getLeftPos() + slot.x + 8, screen.getTopPos() + slot.y + 8 };
		});
	}

	private static int[] hotbar(TestClient test, int index) {
		return test.client(() -> {
			var screen = (AbstractContainerScreen<?>) test.minecraft.gui.screen();
			var slot = screen.getMenu().slots.get(36 + index);
			return new int[] { screen.getLeftPos() + slot.x + 8, screen.getTopPos() + slot.y + 8 };
		});
	}

	/** The inventory slot, main or hotbar, that holds the ring now. */
	private static int[] ringInHotbar(TestClient test) {
		return test.client(() -> {
			var screen = (AbstractContainerScreen<?>) test.minecraft.gui.screen();
			var slot = screen.getMenu().slots.stream()
					.filter(s -> !RingEquipSlot.is(s) && MeRingItem.isRing(s.getItem())).findFirst().orElseThrow();
			return new int[] { screen.getLeftPos() + slot.x + 8, screen.getTopPos() + slot.y + 8 };
		});
	}

	private static ItemStack worn(MinecraftServer server) {
		return RingContent.slot.get(PartRig.player(server));
	}
}
