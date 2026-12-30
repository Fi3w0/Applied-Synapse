package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.ae.AmountField;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/**
 * A player opens a Stock Keeper on a real network, makes a rule with the mouse, types its
 * numbers, ticks refill, and the server ends up with exactly that.
 */
final class StockKeeperScenario implements ClientScenario {
	private static final BlockPos KEEPER = new BlockPos(0, 100, 0);
	/** Where the ingots wait: the first slot of the main inventory, not the hand. */
	private static final int INGOT_SLOT = 9;

	@Override
	public String name() {
		return "stock_keeper";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(StockKeeperScenario::build);
		test.waitServer("the keeper on the network", server -> keeper(server).node().isActive());
		test.onServer(server -> {
			StockKeeperBlockEntity keeper = keeper(server);
			keeper.node().getGrid().getStorageService().getInventory().insert(
					AEItemKey.of(Items.IRON_INGOT), 300, Actionable.MODULATE, IActionSource.ofMachine(keeper));
		});

		test.input.click(TestInput.RIGHT);
		test.waitClient("the Stock Keeper screen", () -> test.minecraft.gui.screen() instanceof StockKeeperScreen);

		test.waitTicks(10);
		test.input.move(1, 1);
		test.screenshot("empty");
		makeRule(test);
		// The new rule is the selected one. The fields are the amount kept loose, then the maximum.
		typeInto(test, 0, "100");
		test.waitServer("target 100", server -> keeper(server).rules().target(0) == 100);
		lowMaximum(test);
		typeInto(test, 1, "4*1k+1000");
		test.waitServer("maximum 5000", server -> keeper(server).rules().options(0).max() == 5000);

		test.waitClient("the result of the sum", () -> fields(test).get(1).getValue().equals("5000"));
		test.check(test.client(() -> ScreenChecks.fromStart(fields(test).get(1))), "the field cuts the start of 5000");
		ScreenChecks.press(test, "gui.applied_synapse.stock_keeper.refill");
		test.waitServer("refill on", server -> keeper(server).rules().options(0).refill());
		// The mouse still rests on the switch: it explains itself.
		test.waitTicks(20);
		test.screenshot("hint");

		test.waitServer("the surplus compressed", server -> keeper(server).store()
				.count(AEItemKey.of(Items.IRON_BLOCK)) > 0);
		test.waitClient("the stored amount on the screen",
				() -> screen(test).getMenu().stored(0) > 0 && screen(test).getMenu().target(0) == 100);
		test.onServer(server -> {
			var stacks = keeper(server).node().getGrid().getStorageService().getInventory().getAvailableStacks();
			long loose = stacks.get(AEItemKey.of(Items.IRON_INGOT));
			long blocks = stacks.get(AEItemKey.of(Items.IRON_BLOCK));
			// The crafter holds the nine ingots of the block it is making.
			long held = keeper(server).crafterBusy() ? 9 : 0;
			test.check(loose + 9 * blocks + held == 300 && loose >= 100,
					"loose " + loose + ", blocks " + blocks + ", held " + held);
		});
		test.input.move(1, 1);
		// The screen follows the network: what is loose now, next to what is to be kept.
		test.waitClient("the loose amount on the screen", () -> {
			int loose = screen(test).getMenu().loose(0);
			return loose >= 100 && loose < 300 && LayoutChecks.uncut(test, I18n.get("gui.applied_synapse.stock_keeper.loose_now", loose));
		});
		test.screenshot("rules");
		typeAcrossResize(test);
		fluidRule(test);

		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}

	/** A maximum under the amount to keep would do nothing it says: the field turns red and tells why. */
	private static void lowMaximum(TestClient test) {
		typeInto(test, 1, "50");
		test.waitServer("maximum 50", server -> keeper(server).rules().options(0).max() == 50);
		test.waitClient("the low maximum in red", () -> isRed(test));
		test.waitTicks(20);
		test.screenshot("low_maximum");
		typeInto(test, 1, "100");
		test.waitServer("maximum 100", server -> keeper(server).rules().options(0).max() == 100);
		test.waitClient("the maximum in its own colour again", () -> !isRed(test));
	}

	private static boolean isRed(TestClient test) {
		return fields(test).get(1) instanceof AmountField field && field.isRed();
	}

	/** Picks the ingots up, clicks the empty ghost slot with them and puts them back. */
	private static void makeRule(TestClient test) {
		Slot[] slots = test.client(() -> {
			var menu = screen(test).getMenu();
			Slot ingots = menu.slots.stream()
					.filter(slot -> slot.getItem().is(Items.IRON_INGOT) && slot.getContainerSlot() == INGOT_SLOT)
					.findFirst().orElseThrow(() -> new AssertionError("no ingots in the screen's inventory"));
			return new Slot[] { ingots, menu.getSlot(0) };
		});
		ScreenChecks.clickPanel(test, slots[0].x + 8, slots[0].y + 8);
		test.waitClient("the ingots on the cursor",
				() -> screen(test).getMenu().getCarried().is(Items.IRON_INGOT));
		ScreenChecks.clickPanel(test, slots[1].x + 8, slots[1].y + 8);
		test.waitServer("the rule", server -> AEItemKey.of(Items.IRON_INGOT).equals(keeper(server).rules().item(0)));
		ScreenChecks.clickPanel(test, slots[0].x + 8, slots[0].y + 8);
		test.waitServer("the ingots back, all 64",
				server -> player(server).getInventory().getItem(INGOT_SLOT).getCount() == 64);
	}

	/** A number still being typed is neither applied nor lost when the window changes. */
	private static void typeAcrossResize(TestClient test) {
		PartScreenScenario.fill(test, 0, "77");
		test.rebuildScreen();
		test.waitTicks(10);
		test.check(test.server(server -> keeper(server).rules().target(0)) == 100, "resizing applied a half-typed number");
		test.check(test.client(() -> fields(test).get(0).getValue()).equals("77"), "resizing lost the typed number");
		test.input.key(InputConstants.KEY_RETURN);
		test.waitServer("target 77", server -> keeper(server).rules().target(0) == 77);
	}

	/** A right click with a bucket makes a fluid rule; an empty hand selects, or removes with a right click. */
	private static void fluidRule(TestClient test) {
		int[] bucket = test.client(() -> screen(test).getMenu().slots.stream()
				.filter(slot -> slot.getItem().is(Items.WATER_BUCKET)).findFirst()
				.map(slot -> new int[] { slot.x + 8, slot.y + 8 }).orElseThrow());
		int[] rule = test.client(() -> {
			Slot slot = screen(test).getMenu().getSlot(1);
			return new int[] { slot.x + 8, slot.y + 8 };
		});
		ScreenChecks.clickPanel(test, bucket[0], bucket[1]);
		rightClickPanel(test, rule[0], rule[1]);
		test.waitServer("a water rule", server -> AEFluidKey.of(Fluids.WATER).equals(keeper(server).rules().key(1)));
		ScreenChecks.clickPanel(test, bucket[0], bucket[1]);
		test.waitTicks(5);
		test.input.move(1, 1);
		test.screenshot("fluid");
		ScreenChecks.clickPanel(test, rule[0], rule[1]);
		test.waitTicks(10);
		test.check(test.server(server -> keeper(server).rules().key(1)) != null, "selecting a rule removed it");
		rightClickPanel(test, rule[0], rule[1]);
		test.waitServer("the water rule gone", server -> keeper(server).rules().key(1) == null);
		test.check(test.server(server -> player(server).getInventory().getItem(INGOT_SLOT + 1).is(Items.WATER_BUCKET)),
				"the bucket did not come back full");
	}

	private static void rightClickPanel(TestClient test, int x, int y) {
		int[] at = test.client(() -> new int[] { screen(test).getLeftPos() + x, screen(test).getTopPos() + y });
		test.input.move(at[0], at[1]);
		test.input.click(TestInput.RIGHT);
	}

	/** Clicks a number field, clears it, types and presses Enter. */
	private static void typeInto(TestClient test, int field, String text) {
		test.waitClient("number field " + field, () -> fields(test).get(field).isVisible());
		int[] at = test.client(() -> {
			EditBox box = fields(test).get(field);
			return new int[] { box.getX() + 4, box.getY() + 4 };
		});
		test.input.clickAt(at[0], at[1]);
		test.waitClient("focus on field " + field, () -> fields(test).get(field).isFocused());
		test.input.key(InputConstants.KEY_END);
		for (int i = 0; i < 16; i++) {
			test.input.key(InputConstants.KEY_BACKSPACE);
		}
		test.input.type(text);
		test.input.key(InputConstants.KEY_RETURN);
	}

	private static java.util.List<EditBox> fields(TestClient test) {
		return screen(test).children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();
	}

	private static StockKeeperScreen screen(TestClient test) {
		if (test.minecraft.gui.screen() instanceof StockKeeperScreen screen) {
			return screen;
		}
		throw new AssertionError("the Stock Keeper screen is not open: " + test.minecraft.gui.screen());
	}

	/** A platform, the network in a row and the player two blocks south, looking at the keeper. */
	static void build(MinecraftServer server) {
		var level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(KEEPER.offset(-3, -1, -2), KEEPER.offset(3, -1, 4))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(KEEPER.west(2), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(KEEPER.west(), AEBlocks.DRIVE.block().defaultBlockState());
		level.setBlockAndUpdate(KEEPER, StockContent.block.get().defaultBlockState());
		if (level.getBlockEntity(KEEPER.west()) instanceof DriveBlockEntity drive) {
			drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		}
		ServerPlayer player = player(server);
		player.getInventory().setItem(INGOT_SLOT, new ItemStack(Items.IRON_INGOT, 64));
		player.getInventory().setItem(INGOT_SLOT + 1, new ItemStack(Items.WATER_BUCKET));
		// Eyes 1.62 up, two blocks from the middle of the keeper: look slightly down, north.
		player.teleportTo(level, KEEPER.getX() + 0.5, KEEPER.getY(), KEEPER.getZ() + 2.5,
				java.util.Set.of(), 180.0F, 30.0F, true);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	static StockKeeperBlockEntity keeper(MinecraftServer server) {
		if (server.overworld().getBlockEntity(KEEPER) instanceof StockKeeperBlockEntity keeper) {
			return keeper;
		}
		throw new AssertionError("no Stock Keeper at " + KEEPER);
	}
}
