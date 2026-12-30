package com.fiw.synapse.neoforge.gametest;

import java.util.List;
import java.util.Map;

import com.fiw.synapse.core.p2p.P2PFrequency;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.p2p.P2PCollector;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PEntry;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.p2p.P2PManagerMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.parts.p2p.MEP2PTunnelPart;
import appeng.parts.p2p.RedstoneP2PTunnelPart;

/** Server game tests for the P2P Manager Card. */
final class P2PManagerTests {
	private static final int BOOT_TICKS = 60;

	private P2PManagerTests() {
	}

	/** Lists tunnels on the bound network (without duplicating ME P2P nodes) and hides foreign ones. */
	static void listsAndIsolates(GameTestHelper helper) {
		Rig rig = buildRig(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			IGrid grid = activeGrid(helper, rig.cablePos);
			List<P2PEntry> entries = P2PCollector.collect(grid);
			check(helper, entries.size() == 4, "expected 4 tunnels on carrier network, got " + entries.size());
			BlockPos foreignPos = rig.foreignTunnel.getBlockEntity().getBlockPos();
			check(helper, entries.stream().noneMatch(e -> e.target().pos().equals(foreignPos)),
					"foreign P2P tunnel leaked into bound network list");
			helper.succeed();
		});
	}

	/** Sets frequency directly, moves an input while preserving outputs, renames, and rejects foreign edits. */
	static void setFrequencyMoveInputAndNegative(GameTestHelper helper) {
		Rig rig = buildRig(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			activeGrid(helper, rig.cablePos);
			var player = helper.makeMockPlayer(GameType.SURVIVAL);
			ItemStack card = new ItemStack(P2PContent.managerCard.get());
			P2PManagerCardItem.setBinding(card, new GridLink(helper.getLevel().dimension(), rig.cablePos));
			player.setItemInHand(InteractionHand.MAIN_HAND, card);
			var menu = new P2PManagerMenu(1, player.getInventory());

			// Set tunnel A as input on 0x1A2B, and tunnel B as output on 0x1A2B.
			short freq = (short) 0x1A2B;
			check(helper, menu.moveInput(PartTarget.of(rig.tunnelA), freq), "moveInput to A failed");
			check(helper, !rig.tunnelA.isOutput() && rig.tunnelA.getFrequency() == freq, "A should be input 1A2B");

			check(helper, menu.setOutputFrequency(PartTarget.of(rig.tunnelB), freq), "set output B failed");
			check(helper, rig.tunnelB.isOutput() && rig.tunnelB.getFrequency() == freq, "B should be output 1A2B");
			check(helper, rig.tunnelB.getInput() == rig.tunnelA, "B should link to input A");

			// Move input of 0x1A2B from A to C: B must now see C as its input and A must be unbound.
			check(helper, menu.moveInput(PartTarget.of(rig.tunnelC), freq), "moveInput to C failed");
			check(helper, !rig.tunnelC.isOutput() && rig.tunnelC.getFrequency() == freq, "C should be input 1A2B");
			check(helper, rig.tunnelA.getFrequency() == P2PFrequency.UNBOUND, "old input A should be unbound");
			check(helper, rig.tunnelB.getInput() == rig.tunnelC, "output B did not follow moved input C");

			// Rename C and verify custom name persists.
			check(helper, menu.rename(PartTarget.of(rig.tunnelC), "Main Redstone"), "rename C failed");
			check(helper, rig.tunnelC.getCustomName() != null
					&& "Main Redstone".equals(rig.tunnelC.getCustomName().getString()), "C custom name missing");

			// Negative cases: frequency 0 cannot be moved as input; foreign tunnel cannot be edited.
			check(helper, !menu.moveInput(PartTarget.of(rig.tunnelA), P2PFrequency.UNBOUND),
					"moveInput with freq 0 should be rejected");
			check(helper, !menu.setOutputFrequency(PartTarget.of(rig.foreignTunnel), freq),
					"editing foreign tunnel frequency should fail");
			check(helper, !menu.rename(PartTarget.of(rig.foreignTunnel), "Hijack"),
					"renaming foreign tunnel should fail");
			check(helper, rig.foreignTunnel.getFrequency() == P2PFrequency.UNBOUND,
					"foreign tunnel frequency was altered");
			check(helper, rig.foreignTunnel.getCustomName() == null, "foreign tunnel name was altered");

			helper.succeed();
		});
	}

	/** A bound card used on another network keeps its own and tells the player how to switch. */
	static void cardTellsAboutAnotherNetwork(GameTestHelper helper) {
		Rig rig = buildRig(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			var player = new HardeningRound24SecurityP2PTests.MenuSpyPlayer(helper.getLevel(), "TwoNetworks");
			ItemStack card = new ItemStack(P2PContent.managerCard.get());
			GridLink first = new GridLink(helper.getLevel().dimension(), rig.cablePos);
			P2PManagerCardItem.setBinding(card, first);
			player.getInventory().setSelectedSlot(0);
			player.getInventory().setItem(0, card);

			use(player, card, rig.tunnelC.getBlockEntity().getBlockPos());
			check(helper, player.lastMenu instanceof P2PManagerMenu, "no screen on the card's own network");
			check(helper, first.equals(P2PManagerCardItem.binding(card)),
					"the card was bound again on the network it already had");
			check(helper, player.lastMessage == null, "a hint on the card's own network: " + player.lastMessage);

			player.clearCaptured();
			BlockPos foreign = rig.foreignTunnel.getBlockEntity().getBlockPos();
			use(player, card, foreign);
			check(helper, player.lastMenu instanceof P2PManagerMenu, "no screen on the other network");
			check(helper, first.equals(P2PManagerCardItem.binding(card)), "a plain click changed the binding");
			check(helper, player.lastMessage != null, "nothing said the list is of another network");
			helper.succeed();
		});
	}

	private static void use(Player player, ItemStack card, BlockPos pos) {
		card.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
	}

	/** Inputs before their outputs, unbound tunnels last, found by name, frequency or role. */
	static void sortsAndFindsRows(GameTestHelper helper) {
		P2PEntry unbound = row(0, "", P2PFrequency.UNBOUND, true);
		P2PEntry out = row(2, "West Wing", (short) 0x1234, true);
		P2PEntry in = row(1, "Core", (short) 0x1234, false);
		var sorted = P2PEntry.sorted(List.of(unbound, out, in));
		check(helper, sorted.equals(List.of(in, out, unbound)), "wrong order: " + sorted);
		for (var search : Map.of("", sorted, "1234", List.of(in, out), " west", List.of(out), "inp", List.of(in),
				"diamond", List.of()).entrySet()) {
			var found = sorted.stream().filter(row -> row.matches(search.getKey())).toList();
			check(helper, found.equals(search.getValue()), "'" + search.getKey() + "' found " + found);
		}
		helper.succeed();
	}

	private static P2PEntry row(int x, String name, short frequency, boolean output) {
		return new P2PEntry(new PartTarget(Level.OVERWORLD, new BlockPos(x, 64, 0), Direction.UP), AEParts.REDSTONE_P2P_TUNNEL.asItem(),
				name, frequency, output, 0, true, true);
	}

	private static Rig buildRig(GameTestHelper helper) {
		var level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cable1 = helper.absolutePos(new BlockPos(1, 1, 1));
		BlockPos cable2 = helper.absolutePos(new BlockPos(2, 1, 1));
		PartHelper.setPart(level, cable1, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		PartHelper.setPart(level, cable2, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));

		RedstoneP2PTunnelPart tunnelA = PartHelper.setPart(level, cable1, Direction.NORTH, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());
		RedstoneP2PTunnelPart tunnelB = PartHelper.setPart(level, cable1, Direction.SOUTH, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());
		RedstoneP2PTunnelPart tunnelC = PartHelper.setPart(level, cable2, Direction.NORTH, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());
		MEP2PTunnelPart meTunnel = PartHelper.setPart(level, cable2, Direction.SOUTH, null,
				AEParts.ME_P2P_TUNNEL.asItem());

		// Separate foreign network
		helper.setBlock(new BlockPos(0, 1, 5), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos foreignCable = helper.absolutePos(new BlockPos(1, 1, 5));
		PartHelper.setPart(level, foreignCable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RedstoneP2PTunnelPart foreign = PartHelper.setPart(level, foreignCable, Direction.NORTH, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());

		check(helper, tunnelA != null && tunnelB != null && tunnelC != null && meTunnel != null && foreign != null,
				"failed to place P2P test tunnels");
		return new Rig(cable1, tunnelA, tunnelB, tunnelC, foreign);
	}

	private static IGrid activeGrid(GameTestHelper helper, BlockPos cablePos) {
		IGrid grid = GridLookup.find(helper.getLevel(), cablePos);
		check(helper, grid != null && grid.getEnergyService().isNetworkPowered(), "carrier grid not powered");
		return grid;
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private record Rig(
			BlockPos cablePos,
			RedstoneP2PTunnelPart tunnelA,
			RedstoneP2PTunnelPart tunnelB,
			RedstoneP2PTunnelPart tunnelC,
			RedstoneP2PTunnelPart foreignTunnel) {
	}
}
