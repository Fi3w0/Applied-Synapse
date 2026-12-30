package com.fiw.synapse.neoforge.clienttest;

import java.util.Set;

import com.fiw.synapse.client.look.HotSpot;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/**
 * A player wears a linked ring with three cards near a real network: the boot sequence and
 * the HUD show, the open key opens the ring screen, and every control of it reaches
 * the server (card and tipped arrow switches, waypoints added, scrolled and removed, cards and
 * the ring shift-clicked, lockdown). The ring shows on the hand in third person.
 */
final class RingScenario implements ClientScenario {
	private static final BlockPos CELL = new BlockPos(2, 100, -2);

	@Override
	public String name() {
		return "me_ring";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> accessPoint(server).isActive());
		test.onServer(RingScenario::equip);
		test.waitClient("the ring online on the client", () -> RingView.status().worn()
				&& RingView.status().status() == RingStatus.ONLINE && RingView.status().network() != null);
		test.waitClient("the boot sequence to end", () -> RingView.bootElapsed() < 0);
		test.screenshot("hud");

		test.input.key(InputConstants.KEY_N);
		test.waitClient("the ring screen", () -> test.minecraft.gui.screen() instanceof RingScreen);
		test.waitTicks(5);
		ScreenChecks.insideWindow(test);

		// The eye switches the HUD card, in the slot of its own.
		for (boolean on : new boolean[] { false, true }) {
			test.input.clickAt(button(test, 1)[0], button(test, 1)[1]);
			test.waitServer("the HUD card switched " + on,
					server -> MeRingItem.options(worn(server)).enabled(RingCard.HUD) == on);
		}
		// The buttons in order: tipped arrows, the eye, the food page, four card switches (the first is Auto-feed's), the
		// crosses of four waypoint rows, add, lockdown.
		test.input.clickAt(button(test, 3)[0], button(test, 3)[1]);
		test.waitServer("Auto-feed switched off",
				server -> !MeRingItem.options(worn(server)).enabled(RingCard.AUTO_FEED));
		test.input.clickAt(button(test, 0)[0], button(test, 0)[1]);
		test.waitServer("tipped arrows allowed", server -> MeRingItem.options(worn(server)).tippedArrows());

		int[] field = test.client(() -> {
			EditBox box = test.minecraft.gui.screen().children().stream().filter(EditBox.class::isInstance)
					.map(EditBox.class::cast).findFirst().orElseThrow();
			return new int[] { box.getX() + 4, box.getY() + 4, box.getRight() + 20, box.getY() + 4 };
		});
		test.input.clickAt(field[0], field[1]);
		test.input.type("Base");
		test.input.clickAt(field[2], field[3]);
		test.waitServer("the waypoint on the ring", server -> {
			var waypoints = MeRingItem.waypoints(worn(server));
			return waypoints.size() == 1 && waypoints.getFirst().name().equals("Base");
		});
		test.waitClient("the waypoint on the screen", () -> RingView.status().waypoints().size() == 1);
		test.input.move(1, 1);
		test.screenshot("screen");
		// A long name is cut in the list; the pointer on it shows the whole of it.
		test.input.clickAt(field[0], field[1]);
		test.input.type("Granja de hierro del norte");
		test.input.clickAt(field[2], field[3]);
		test.waitClient("the second waypoint", () -> RingView.status().waypoints().size() == 2);
		int[] corner = test.client(() -> {
			var screen = (RingScreen) test.minecraft.gui.screen();
			return new int[] { screen.getLeftPos(), screen.getTopPos() };
		});
		test.input.move(corner[0] + 200, corner[1] + 149);
		test.screenshot("waypoint_tooltip");
		// Only the cross removes: a click on the tail of a long name must not.
		test.input.clickAt(corner[0] + 286, corner[1] + 149);
		test.waitTicks(10);
		test.check(test.server(server -> MeRingItem.waypoints(worn(server)).size()) == 2,
				"a click on a waypoint's name removed it");
		for (int i = 3; i <= 6; i++) {
			test.input.clickAt(field[0], field[1]);
			test.input.type("Punto " + i);
			test.input.key(InputConstants.KEY_RETURN);
		}
		test.waitClient("six waypoints", () -> RingView.status().waypoints().size() == 6);
		// Two rows down the first cross belongs to the third waypoint.
		test.input.move(corner[0] + 200, corner[1] + 149);
		scroll(test, -1);
		scroll(test, -1);
		test.input.clickAt(button(test, 7)[0], button(test, 7)[1]);
		test.waitServer("the third waypoint removed", server -> {
			var left = MeRingItem.waypoints(worn(server));
			return left.size() == 5 && left.stream().noneMatch(waypoint -> waypoint.name().equals("Punto 3"));
		});
		test.waitClient("five waypoints", () -> RingView.status().waypoints().size() == 5);
		// Without a name the button still saves the place; Enter in the empty field does nothing.
		test.input.clickAt(field[0], field[1]);
		test.input.key(InputConstants.KEY_RETURN);
		test.waitTicks(10);
		test.input.clickAt(field[2], field[3]);
		String numbered = net.minecraft.client.resources.language.I18n.get("gui.applied_synapse.ring.waypoint_name", 1);
		test.waitServer("a numbered waypoint", server -> {
			var all = MeRingItem.waypoints(worn(server));
			return all.size() == 6 && all.getLast().name().equals(numbered);
		});

		shiftClicks(test);

		test.waitClient("the right to lock down", () -> RingView.status().canLockdown());
		test.input.clickAt(button(test, 12)[0], button(test, 12)[1]);
		test.waitServer("the network locked", server -> station(server).isLockdown());
		test.waitClient("lockdown on the screen", () -> RingView.status().lockdown());
		test.input.move(1, 1);
		test.waitTicks(20);
		test.screenshot("lockdown");
		test.input.clickAt(button(test, 12)[0], button(test, 12)[1]);
		test.waitServer("the network unlocked", server -> !station(server).isLockdown());

		// Taking the ring off leaves an empty board.
		test.client(() -> quickMove(test, 0));
		test.waitServer("the ring taken off", server -> worn(server).isEmpty());
		test.waitClient("no ring on the client", () -> !RingView.status().worn());
		test.input.move(1, 1);
		test.waitTicks(20);
		test.screenshot("no_ring");
		// An empty bay lists the cards that go in it.
		test.input.move(corner[0] + 39, corner[1] + 37);
		test.waitTicks(3);
		test.screenshot("empty_bay");
		test.client(() -> {
			var slots = ((RingScreen) test.minecraft.gui.screen()).getMenu().slots;
			for (int slot = 5; slot < slots.size(); slot++) {
				if (MeRingItem.isRing(slots.get(slot).getItem())) {
					quickMove(test, slot);
					return;
				}
			}
		});
		test.waitServer("the ring back on", server -> !worn(server).isEmpty());
		test.input.key(InputConstants.KEY_N);
		test.waitClient("the ring's key to close the screen", () -> test.minecraft.gui.screen() == null);

		test.client(() -> test.minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		test.waitClient("the ring worn again on the client", () -> RingView.status().worn());
		test.waitClient("the boot sequence to end again", () -> RingView.bootElapsed() < 0);
		test.waitTicks(10);
		test.screenshot("hand");
		test.client(() -> test.minecraft.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** Shift-click takes the first card out to the inventory and puts it back in a bay. */
	private static void shiftClicks(TestClient test) {
		test.client(() -> quickMove(test, 1));
		test.waitServer("Auto-feed out of the ring",
				server -> !MeRingItem.installed(worn(server), RingCard.AUTO_FEED));
		test.client(() -> {
			var slots = ((RingScreen) test.minecraft.gui.screen()).getMenu().slots;
			for (int slot = 5; slot < slots.size(); slot++) {
				if (slots.get(slot).getItem().is(RingContent.card(RingCard.AUTO_FEED))) {
					quickMove(test, slot);
					return;
				}
			}
		});
		test.waitServer("Auto-feed back in the ring",
				server -> MeRingItem.installed(worn(server), RingCard.AUTO_FEED));
	}

	/** What a shift-click on the slot sends; the injected mouse cannot hold shift down. */
	private static void quickMove(TestClient test, int slot) {
		var menu = ((RingScreen) test.minecraft.gui.screen()).getMenu();
		test.minecraft.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.QUICK_MOVE,
				test.minecraft.player);
	}

	private static void scroll(TestClient test, double amount) {
		test.client(() -> {
			var screen = (RingScreen) test.minecraft.gui.screen();
			screen.mouseScrolled(screen.getLeftPos() + 200, screen.getTopPos() + 149, 0, amount);
		});
	}

	/** A point inside the screen's button with this index. */
	private static int[] button(TestClient test, int index) {
		return test.client(() -> {
			HotSpot button = test.minecraft.gui.screen().children().stream().filter(HotSpot.class::isInstance)
					.map(HotSpot.class::cast).skip(index).findFirst().orElseThrow();
			return new int[] { button.getX() + 4, button.getY() + 4 };
		});
	}

	static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(CELL.offset(-5, -1, -2), CELL.offset(2, -1, 7))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		BlockState accessPoint = AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState();
		if (accessPoint.hasProperty(BlockStateProperties.FACING)) {
			accessPoint = accessPoint.setValue(BlockStateProperties.FACING, Direction.UP);
		}
		level.setBlockAndUpdate(CELL.above(), accessPoint);
		level.setBlockAndUpdate(CELL.west(), AEBlocks.DRIVE.block().defaultBlockState());
		if (level.getBlockEntity(CELL.west()) instanceof DriveBlockEntity drive) {
			drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		}
		level.setBlockAndUpdate(CELL.north(), SecurityContent.block.get().defaultBlockState());
		station(server).placedBy(PartRig.player(server));
		stand(server);
	}

	/** In front of the network, looking at it. */
	static void stand(MinecraftServer server) {
		PartRig.player(server).teleportTo(server.overworld(), CELL.getX() - 1.5, CELL.getY(), CELL.getZ() + 5.5,
				Set.of(), 180.0F, 10.0F, true);
	}

	static void equip(MinecraftServer server) {
		var grid = accessPoint(server).getGrid();
		grid.getStorageService().getInventory().insert(AEItemKey.of(Items.BREAD), 32, Actionable.MODULATE,
				IActionSource.empty());
		grid.getStorageService().getInventory().insert(AEItemKey.of(Items.ARROW), 64, Actionable.MODULATE,
				IActionSource.empty());
		ItemStack ring = new ItemStack(RingContent.ring.get());
		GridLinkables.get(ring.getItem()).link(ring, GlobalPos.of(server.overworld().dimension(), CELL.above()));
		var cards = MeRingItem.cards(ring);
		cards.addItems(new ItemStack(RingContent.card(RingCard.AUTO_FEED)));
		cards.addItems(new ItemStack(RingContent.card(RingCard.HUD)));
		cards.addItems(new ItemStack(RingContent.card(RingCard.ARROW_SUPPLY)));
		((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
		RingContent.slot.set(PartRig.player(server), ring);
	}

	static WirelessAccessPointBlockEntity accessPoint(MinecraftServer server) {
		return (WirelessAccessPointBlockEntity) server.overworld().getBlockEntity(CELL.above());
	}

	private static SecurityStationBlockEntity station(MinecraftServer server) {
		return (SecurityStationBlockEntity) server.overworld().getBlockEntity(CELL.north());
	}

	static ItemStack worn(MinecraftServer server) {
		return RingContent.slot.get(PartRig.player(server));
	}
}
