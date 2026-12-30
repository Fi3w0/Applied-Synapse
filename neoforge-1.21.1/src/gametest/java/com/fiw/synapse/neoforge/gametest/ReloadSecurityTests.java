package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.grid;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.player;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.UUID;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.helpers.InventoryAction;
import appeng.parts.reporting.ItemTerminalPart;
import appeng.core.definitions.AEParts;

/** Security and sharing across a chunk reload: who belongs, who is trusted, and what was taken today. */
final class ReloadSecurityTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/**
	 * A stranger's terminal was on the network before the station, so the station admitted it.
	 * After the terminal and the station both reload, the terminal is still a member, the trusted
	 * player, the lockdown and the log are kept, and a new cable from the stranger is still cut.
	 */
	static void stationAndAdmissionSurvive(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer stranger = player(helper, "Stranger");
		ServerPlayer friend = player(helper, "Friend");
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get(), stranger);
		station(helper, STATION, owner);
		IPart[] after = new IPart[2];
		UUID[] key = new UUID[1];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(STATION));
					check(helper, terminal.getGridNode().getGrid() == station.node().getGrid(),
							"the admitted terminal was cut before any reload");
					station.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
					station.setLockdown(true);
					station.record(new LogEntry<>(1L, owner.getUUID(), "Owner", LogEntry.Action.TAKE, IRON, 3,
							LogEntry.CraftState.NONE, null));
					key[0] = station.key();
					ReloadBusTests.reload(helper, STATION);
					after[0] = ((IPartHost) ReloadBusTests.reload(helper, CABLE)).getPart(Direction.NORTH);
				})
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(STATION));
					check(helper, station.key().equals(key[0]), "the station got a new key on reload");
					check(helper, station.trust() != null && station.trust().isOwner(owner.getUUID())
							&& station.trust().isTrusted(friend.getUUID()), "trust lost on reload");
					check(helper, station.isLockdown(), "lockdown lost on reload");
					check(helper, station.log().lines().size() == 1, "log after reload: " + station.log().lines());
					check(helper, after[0] != null && after[0].getGridNode().getGrid() == station.node().getGrid()
							&& !after[0].getGridNode().getConnections().isEmpty(),
							"the admitted terminal became a stranger after reload");
					after[1] = SecurityNetwork.cable(helper, CABLE.south(), stranger);
				})
				.thenIdle(5)
				.thenExecute(() -> check(helper, after[1].getGridNode().getGrid() != grid(helper, after[0]),
						"a new cable from the stranger joined after reload"))
				.thenSucceed();
	}

	/**
	 * A visitor takes their daily 10 iron; the terminal reloads. The limits, public list, log and
	 * the visitor's count come back, so a reload is no way around the limit, and the owner still
	 * manages the terminal.
	 */
	@SuppressWarnings("unchecked")
	static void communityLimitsSurvive(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer visitor = player(helper, "Visitor");
		CommunityTerminalPart terminal = SecurityNetwork.build(helper,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get(), owner);
		CommunityTerminalPart[] loaded = new CommunityTerminalPart[1];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, terminal, IRON, 100);
					terminal.publicConfig().setStack(0, new GenericStack(IRON, 1));
					terminal.setLimits(new DailyLimits.Limits(10, 0));
					new CommunityTests.TestMenu(visitor, terminal).click(visitor, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, visitor.getInventory().countItem(Items.IRON_INGOT) == 10, "first take");
					loaded[0] = (CommunityTerminalPart) ((IPartHost) ReloadBusTests.reload(helper, CABLE))
							.getPart(Direction.NORTH);
				})
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					CommunityTerminalPart t = loaded[0];
					check(helper, t.limits().perItem() == 10 && t.isPublic(IRON), "settings lost on reload");
					check(helper, t.takenToday(visitor) == 10, "today's count after reload: " + t.takenToday(visitor));
					check(helper, t.logLines().size() == 1 && t.logLines().getFirst().action() == LogEntry.Action.TAKE,
							"log after reload: " + t.logLines());
					check(helper, t.mayManage(owner) && !t.mayManage(visitor), "managers changed on reload");
					new CommunityTests.TestMenu(visitor, t).click(visitor, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, visitor.getInventory().countItem(Items.IRON_INGOT) == 10,
							"the reload let the visitor take more: " + visitor.getInventory().countItem(Items.IRON_INGOT));
					check(helper, SecurityNetwork.stored(helper, t, IRON) == 90, "iron left "
							+ SecurityNetwork.stored(helper, t, IRON));
				})
				.thenSucceed();
	}

	private ReloadSecurityTests() {
	}
}
