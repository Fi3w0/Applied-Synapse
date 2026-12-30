package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.DeviceMarker;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;
import appeng.parts.p2p.P2PTunnelPart;

/**
 * The P2P Manager Card on a network with four redstone tunnels: name one across a change of
 * window size, make it an input, link another to it, and look at bound rows of both roles.
 */
final class FullTunnelsScenario implements ClientScenario {
	private static final BlockPos SECOND = PartRig.CABLE.east();

	@Override
	public String name() {
		return "p2p_manager_full";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(FullTunnelsScenario::build);
		test.waitTicks(40);
		test.input.click(TestInput.RIGHT);
		test.waitClient("four tunnels", () -> test.minecraft.gui.screen() instanceof P2PManagerScreen screen
				&& screen.getMenu().snapshot().get().entries().size() == 4);

		ScreenChecks.clickPanel(test, 150, 38 + 9);
		PartScreenScenario.fill(test, 1, "A door");
		test.rebuildScreen();
		ScreenChecks.press(test, "gui.applied_synapse.p2p_manager.rename");
		test.waitTicks(20);
		String names = test.client(() -> String.join("|", ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu()
				.snapshot().get().entries().stream().map(entry -> entry.customName()).toList()));
		test.check(names.equals("A door|||"), "typed a name, resized, renamed: the tunnels are called " + names);

		ScreenChecks.press(test, "gui.applied_synapse.p2p_manager.new_input");
		test.waitClient("a frequency", () -> ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().entries()
				.getFirst().frequency() != 0);
		String frequency = test.client(() -> com.fiw.synapse.core.p2p.P2PFrequency.format(
				((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().entries().getFirst().frequency()));
		// The new frequency is in the field, and stays there for the unbound tunnel to link.
		test.waitClient("the new frequency in the field",
				() -> ScreenChecks.fields(test).get(2).getValue().equals(frequency));
		ScreenChecks.clickPanel(test, 150, 38 + 19 + 9);
		test.waitTicks(5);
		test.check(test.client(() -> ScreenChecks.fields(test).get(2).getValue()).equals(frequency),
				"choosing an unbound tunnel cleared the frequency");
		ScreenChecks.press(test, "gui.applied_synapse.p2p_manager.set_output");
		test.waitServer("one output linked", server -> java.util.stream.IntStream.range(0, 4)
				.filter(i -> tunnel(server, i).isOutput() && tunnel(server, i).getFrequency() != 0).count() == 1);
		test.waitTicks(20);
		test.input.move(1, 1);
		test.screenshot("linked");
		// The search knows the role in the player's language.
		long outputs = test.client(() -> {
			String word = I18n.get("gui.applied_synapse.p2p_manager.search_output");
			return ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().entries().stream()
					.filter(entry -> entry.matches(word)).count();
		});
		test.check(outputs == 1, "searching for outputs finds " + outputs + " tunnels");
		showInWorld(test);
		openOnTunnel(test);
		otherType(test);
	}

	/** A right click on a row closes the screen and outlines the tunnel. */
	private static void showInWorld(TestClient test) {
		int[] row = test.client(() -> {
			var screen = (P2PManagerScreen) test.minecraft.gui.screen();
			return new int[] { screen.getLeftPos() + 150, screen.getTopPos() + 38 + 9 };
		});
		test.input.move(row[0], row[1]);
		test.waitTicks(20);
		test.screenshot("row_tip");
		BlockPos first = test.client(() -> ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().entries().getFirst()
				.target().pos());
		test.input.click(TestInput.RIGHT);
		test.waitClient("the tunnel outlined", () -> test.minecraft.gui.screen() == null
				&& first.equals(DeviceMarker.shown()));
		test.waitTicks(5);
		test.screenshot("shown");
	}

	/** The card used on a named tunnel opens with that one chosen, its name in the field. */
	private static void openOnTunnel(TestClient test) {
		test.onServer(server -> {
			PartTarget.rename(tunnel(server, 0), "In front");
			PartRig.lookAt(server, 35.0F);
		});
		ScreenChecks.openByUse(test, P2PManagerScreen.class);
		test.waitClient("the clicked tunnel chosen",
				() -> ScreenChecks.fields(test).get(1).getValue().equals("In front"));
		test.input.move(1, 1);
		test.screenshot("clicked_tunnel");
	}

	/** An item tunnel cannot become the input on the frequency of a redstone link: the button is off and says why. */
	private static void otherType(TestClient test) {
		test.check(ScreenChecks.active(test, "gui.applied_synapse.p2p_manager.move_input"),
				"Move Input is off for the input's own type");
		test.onServer(server -> PartHelper.setPart(server.overworld(), SECOND, Direction.UP, null,
				AEParts.ITEM_P2P_TUNNEL.get()));
		test.waitClient("the item tunnel in the list", () -> itemRow(test) >= 0);
		ScreenChecks.clickPanel(test, 150, 38 + 9 + 19 * test.client(() -> itemRow(test)));
		test.waitTicks(5);
		test.check(!ScreenChecks.active(test, "gui.applied_synapse.p2p_manager.move_input"),
				"an item tunnel can take the frequency of a redstone input");
		test.check(ScreenChecks.active(test, "gui.applied_synapse.p2p_manager.new_input"),
				"an item tunnel cannot get a new frequency");
		test.screenshot("other_type");
	}

	private static int itemRow(TestClient test) {
		return ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().entries().stream()
				.map(entry -> entry.item()).toList().indexOf(AEParts.ITEM_P2P_TUNNEL.asItem());
	}

	private static void build(MinecraftServer server) {
		var level = server.overworld();
		PartRig.build(server, AEParts.REDSTONE_P2P_TUNNEL::asItem);
		PartHelper.setPart(level, SECOND, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		for (int i = 1; i < 4; i++) {
			PartHelper.setPart(level, pos(i), side(i), null, AEParts.REDSTONE_P2P_TUNNEL.get());
		}
		ItemStack card = new ItemStack(P2PContent.managerCard.get());
		P2PManagerCardItem.setBinding(card, new GridLink(level.dimension(), PartRig.CABLE));
		PartRig.lookAt(server, -60.0F);
		PartRig.player(server).getInventory().setSelectedSlot(0);
		PartRig.player(server).getInventory().setItem(0, card);
	}

	private static BlockPos pos(int i) {
		return i < 2 ? PartRig.CABLE : SECOND;
	}

	private static Direction side(int i) {
		return i % 2 == 0 ? Direction.SOUTH : Direction.NORTH;
	}

	private static P2PTunnelPart<?> tunnel(MinecraftServer server, int i) {
		return (P2PTunnelPart<?>) PartHelper.getPart(server.overworld(), pos(i), side(i));
	}
}
