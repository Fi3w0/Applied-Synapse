package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.DRIVE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.player;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import java.util.List;

import com.fiw.synapse.core.integration.NetworkMapMath;
import com.fiw.synapse.integration.NetworkMapCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.CommonHooks;

import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.core.network.serverbound.PartLeftClickPacket;

/**
 * Hardening round 44: ways into a guarded network that open no screen. Each goes through the
 * packet or event of a real click, so other mods' listeners run in the order they have in a game.
 */
final class HardeningRound44Tests {
	private static final AEItemKey DIAMOND = AEItemKey.of(Items.DIAMOND);
	private static final int STORED = 100;

	private HardeningRound44Tests() {
	}

	/** A left click on AE2's Conversion Monitor takes a stack, or one item while sneaking, with no screen. */
	static void leftClickOnMonitor(GameTestHelper helper) {
		var monitor = SecurityNetwork.build(helper, AEParts.CONVERSION_MONITOR.get());
		ServerPlayer owner = player(helper, "Owner44");
		ServerPlayer friend = player(helper, "Friend44");
		ServerPlayer stranger = player(helper, "Stranger44");
		var station = station(helper, STATION, owner);
		station.addTrusted(friend.getUUID(), "Friend44");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, monitor, DIAMOND, STORED);
					monitor.onUseItemOn(new ItemStack(Items.DIAMOND), owner, InteractionHand.MAIN_HAND, Vec3.ZERO);
					check(helper, DIAMOND.equals(monitor.getDisplayed()), "the monitor shows " + monitor.getDisplayed());

					leftClick(helper, stranger, false);
					leftClick(helper, stranger, true);
					check(helper, SecurityNetwork.stored(helper, monitor, DIAMOND) == STORED,
							"a stranger took " + stranger.getInventory().countItem(Items.DIAMOND));
					leftClick(helper, friend, true);
					check(helper, friend.getInventory().countItem(Items.DIAMOND) == 1, "a trusted player was refused");

					station.setLockdown(true);
					leftClick(helper, friend, true);
					check(helper, friend.getInventory().countItem(Items.DIAMOND) == 1, "taken during lockdown");
					leftClick(helper, owner, true);
					check(helper, owner.getInventory().countItem(Items.DIAMOND) == 1, "the owner was refused");
				})
				.thenSucceed();
	}

	private static void leftClick(GameTestHelper helper, ServerPlayer player, boolean sneaking) {
		new PartLeftClickPacket(onNorthPart(helper), sneaking).handleOnServer(player);
	}

	/** AE2 takes blocks and parts down in its own listener of the click, which must not run before the guard. */
	static void strangerWrench(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = player(helper, "Owner44");
		ServerPlayer stranger = player(helper, "Stranger44");
		station(helper, STATION, owner);
		BlockPos drive = helper.absolutePos(DRIVE);
		var onDrive = new BlockHitResult(Vec3.atCenterOf(drive), Direction.UP, drive, false);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					sneakWithWrench(stranger, onDrive);
					check(helper, helper.getBlockState(DRIVE).is(AEBlocks.DRIVE.block()),
							"a stranger's wrench took the drive");
					sneakWithWrench(stranger, onNorthPart(helper));
					check(helper, terminalIsThere(helper), "a stranger's wrench took the terminal");

					sneakWithWrench(owner, onNorthPart(helper));
					check(helper, !terminalIsThere(helper), "the owner's wrench did nothing");
				})
				.thenSucceed();
	}

	private static void sneakWithWrench(ServerPlayer player, BlockHitResult hit) {
		player.setItemInHand(InteractionHand.MAIN_HAND, AEItems.CERTUS_QUARTZ_WRENCH.stack());
		player.setShiftKeyDown(true);
		CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, hit.getBlockPos(), hit);
	}

	private static boolean terminalIsThere(GameTestHelper helper) {
		return PartHelper.getPart(helper.getLevel(), helper.absolutePos(CABLE), Direction.NORTH) != null;
	}

	private static BlockHitResult onNorthPart(GameTestHelper helper) {
		BlockPos cable = helper.absolutePos(CABLE);
		return new BlockHitResult(Vec3.atLowerCornerOf(cable).add(0.5, 0.5, 0.05), Direction.NORTH, cable, false);
	}

	/** Lockdown shuts trusted players out, but they are still no intruders to the owner's ring. */
	static void lockedOutFriendIsNoIntruder(GameTestHelper helper) {
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = player(helper, "Owner44");
		ServerPlayer friend = player(helper, "Friend44");
		ServerPlayer stranger = player(helper, "Stranger44");
		var station = station(helper, STATION, owner);
		station.addTrusted(friend.getUUID(), "Friend44");
		BlockPos cable = helper.absolutePos(CABLE);
		var points = List.of(new NetworkMapMath.Pos3(cable.getX(), cable.getY(), cable.getZ()));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					friend.setPos(Vec3.atCenterOf(cable));
					stranger.setPos(Vec3.atCenterOf(cable).add(3, 0, 0));
					station.setLockdown(true);
					var alert = NetworkMapCollector.detectIntrusion(List.of(owner, friend, stranger),
							SecurityNetwork.grid(helper, terminal), points);
					check(helper, alert != null && alert.intruderName().equals("Stranger44"), "alert: " + alert);
				})
				.thenSucceed();
	}
}
