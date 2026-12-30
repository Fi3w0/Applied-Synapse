package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunitySettingsScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.client.security.LogList;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.neoforge.gametest.PerfMeter;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.security.StationMenu;
import com.fiw.synapse.security.StationView;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/**
 * The security group on a real network: the owner opens the Community Terminal, its log and
 * its settings (and sets a limit), then the Security Station:
 * scrolls and searches its log, locks and unlocks the network, and removes a trusted player.
 */
final class SecurityScenario implements ClientScenario {
	private static final BlockPos STATION = PartRig.CABLE.east();
	private static final UUID FRIEND = UUID.nameUUIDFromBytes("Alex".getBytes());

	@Override
	public String name() {
		return "security";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> PartRig.build(server, CommunityContent.item));
		test.onServer(SecurityScenario::placeStation);
		test.waitServer("the terminal on the network", server -> terminal(server) != null
				&& terminal(server).getGridNode() != null && terminal(server).getGridNode().isActive());
		// Empty states first: nothing logged at the terminal or the station, nobody else online.
		test.input.click(TestInput.RIGHT);
		test.waitClient("the Community Terminal", () -> test.minecraft.gui.screen() instanceof CommunityTerminalScreen);
		test.waitTicks(5);
		clickButton(test, "gui.applied_synapse.community_terminal.log");
		test.waitClient("the log screen", () -> test.minecraft.gui.screen() instanceof CommunityLogScreen);
		test.waitTicks(10);
		test.input.move(1, 1);
		test.screenshot("terminal_log_empty");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
		faceStation(test);
		test.input.click(TestInput.RIGHT);
		test.waitClient("the station screen", () -> test.minecraft.gui.screen() instanceof StationScreen);
		test.waitTicks(20);
		test.input.move(1, 1);
		test.screenshot("station_empty");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
		test.onServer(server -> PartRig.lookAt(server, 35.0F));

		test.onServer(SecurityScenario::fill);
		test.waitTicks(10);

		test.input.click(TestInput.RIGHT);
		test.waitClient("the Community Terminal", () -> test.minecraft.gui.screen() instanceof CommunityTerminalScreen);
		test.waitTicks(10);
		ScreenChecks.insideWindow(test);
		test.input.move(1, 1);
		test.screenshot("terminal");

		clickButton(test, "gui.applied_synapse.community_terminal.log");
		test.waitServer("the log menu on the server", server -> PartRig.player(server).containerMenu
				instanceof CommunityLogMenu);
		test.waitClient("the log screen", () -> test.minecraft.gui.screen() instanceof CommunityLogScreen);
		test.waitTicks(10);
		ScreenChecks.insideWindow(test);
		test.screenshot("terminal_log");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);

		test.input.click(TestInput.RIGHT);
		test.waitClient("the Community Terminal", () -> test.minecraft.gui.screen() instanceof CommunityTerminalScreen);
		test.waitTicks(5);
		clickButton(test, "gui.applied_synapse.community_terminal.settings");
		test.waitClient("the settings screen", () -> test.minecraft.gui.screen() instanceof CommunitySettingsScreen);
		test.waitTicks(5);
		ScreenChecks.insideWindow(test);
		PartScreenScenario.type(test, 0, "16");
		test.waitServer("a limit of 16 per item", server -> terminal(server).limits().perItem() == 16);
		test.input.move(1, 1);
		test.screenshot("terminal_settings");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);

		// Turn to the station east of the cable.
		faceStation(test);
		test.input.click(TestInput.RIGHT);
		test.waitClient("the station screen", () -> test.minecraft.gui.screen() instanceof StationScreen);
		test.waitClient("the trusted list", () -> ((StationScreen) test.minecraft.gui.screen()).getMenu().view()
				.trusted().size() == 1);
		ScreenChecks.insideWindow(test);
		int[] corner = test.client(() -> {
			var screen = (StationScreen) test.minecraft.gui.screen();
			return new int[] { screen.getLeftPos(), screen.getTopPos() };
		});
		test.input.move(1, 1);
		test.waitTicks(20);
		test.screenshot("station");
		test.input.move(corner[0] + 230, corner[1] + 90);
		scroll(test, 230, 90, -1);
		test.waitTicks(2);
		test.screenshot("station_log_scrolled");
		scroll(test, 230, 90, 1);

		test.input.clickAt(corner[0] + 200, corner[1] + 54);
		test.input.type("alex");
		test.input.move(1, 1);
		test.waitTicks(2);
		test.check(test.client(() -> ScreenChecks.fields(test).getFirst().getValue()).equals("alex"),
				"the search field took no text");
		test.screenshot("station_search");
		long bytes = test.client(SecurityScenario::searchBytes);
		test.check(bytes < 500, "a tick with an unchanged search allocates " + bytes + " bytes");
		test.input.type("zzz");
		test.waitTicks(2);
		RuleStatesScenario.expect(test, Component.translatable("gui.applied_synapse.log.no_match"));
		for (int i = 0; i < 3; i++) {
			test.input.key(InputConstants.KEY_BACKSPACE);
		}
		for (int i = 0; i < 4; i++) {
			test.input.key(InputConstants.KEY_BACKSPACE);
		}

		clickButton(test, "gui.applied_synapse.security_station.lockdown_on");
		test.waitServer("the network locked", server -> station(server).isLockdown());
		test.waitClient("lockdown on the screen", () -> ((StationScreen) test.minecraft.gui.screen()).getMenu().view()
				.lockdown());
		test.input.move(1, 1);
		test.waitTicks(5);
		test.screenshot("station_lockdown");
		clickButton(test, "gui.applied_synapse.security_station.lockdown_off");
		test.waitServer("the network unlocked", server -> !station(server).isLockdown());
		test.waitTicks(5);

		// The cross of the first trusted name.
		test.input.clickAt(corner[0] + 161, corner[1] + 67);
		test.waitServer("Alex removed", server -> !station(server).trust().isTrusted(FRIEND));
		test.waitClient("nobody trusted", () -> ((StationScreen) test.minecraft.gui.screen()).getMenu().view()
				.trusted().isEmpty());
		test.input.move(1, 1);
		test.screenshot("station_nobody");
		test.client(() -> showCrowd((StationScreen) test.minecraft.gui.screen()));
		test.waitTicks(3);
		scroll(test, 60, 75, -1);
		test.input.move(corner[0] + 60, corner[1] + 134);
		test.screenshot("station_crowd");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}

	/** Full lists on the client only: a single-player test has nobody else to trust. */
	private static void showCrowd(StationScreen screen) {
		StationView now = screen.getMenu().view();
		List<StationView.Member> trusted = List.of(member("Alex"), member("Kira_77"), member("Nora"),
				member("ANameOf16Letters"), member("Bruno"), member("Lucia"));
		List<StationView.Member> online = List.of(member("Steve_Mx"), member("ANameOf16Lettrs"), member("Zoe"));
		try {
			var set = StationMenu.class.getDeclaredMethod("setView", StationView.class);
			set.setAccessible(true);
			set.invoke(screen.getMenu(),
					new StationView(now.status(), now.lockdown(), "ANameOf16Letters", trusted, online, now.log()));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static StationView.Member member(String name) {
		return new StationView.Member(UUID.nameUUIDFromBytes(name.getBytes()), name);
	}

	private static void scroll(TestClient test, int x, int y, double amount) {
		test.client(() -> {
			var screen = (StationScreen) test.minecraft.gui.screen();
			screen.mouseScrolled(screen.getLeftPos() + x, screen.getTopPos() + y, 0, amount);
		});
	}

	private static void faceStation(TestClient test) {
		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(), PartRig.CABLE.getX() + 0.5,
				PartRig.CABLE.getY(), PartRig.CABLE.getZ() + 2.5, Set.of(), -153.4F, 26.6F, true));
		test.waitTicks(10);
	}

	private static void placeStation(MinecraftServer server) {
		var level = server.overworld();
		level.setBlockAndUpdate(STATION, SecurityContent.block.get().defaultBlockState());
		station(server).placedBy(PartRig.player(server));
		station(server).addTrusted(FRIEND, "Alex");
	}

	private static void fill(MinecraftServer server) {
		CommunityTerminalPart terminal = terminal(server);
		AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
		AEItemKey gold = AEItemKey.of(Items.GOLD_INGOT);
		var storage = terminal.getGridNode().getGrid().getStorageService().getInventory();
		storage.insert(iron, 640, Actionable.MODULATE, IActionSource.empty());
		storage.insert(gold, 200, Actionable.MODULATE, IActionSource.empty());
		storage.insert(AEItemKey.of(Items.DIAMOND), 32, Actionable.MODULATE, IActionSource.empty());
		terminal.publicConfig().setStack(0, new GenericStack(iron, 1));
		terminal.publicConfig().setStack(1, new GenericStack(gold, 1));
		// Sample lines so the log screens have rows; the game tests cover real logging.
		ServerPlayer player = PartRig.player(server);
		long now = System.currentTimeMillis();
		List<LogEntry<AEKey>> lines = List.of(
				LogEntry.<AEKey>move(now - 600_000, FRIEND, "Alex", LogEntry.Action.TAKE, iron, 64),
				LogEntry.<AEKey>move(now - 300_000, player.getUUID(), player.getGameProfile().name(), LogEntry.Action.INSERT,
						gold, 200),
				LogEntry.<AEKey>move(now - 280_000, FRIEND, "ANameOf16Letters", LogEntry.Action.INSERT, iron, 123_456),
				LogEntry.<AEKey>move(now - 200_000, FRIEND, "Kira_77", LogEntry.Action.TAKE, gold, 12),
				LogEntry.<AEKey>craft(now - 60_000, FRIEND, "Alex", AEItemKey.of(Items.IRON_BLOCK), 4, UUID.randomUUID()));
		for (LogEntry<AEKey> entry : lines) {
			terminal.record(entry);
			station(server).record(entry);
		}
	}

	private static void clickButton(TestClient test, String key) {
		int[] at = test.client(() -> {
			for (var child : test.minecraft.gui.screen().children()) {
				if (child instanceof AbstractWidget widget && widget.isVisible()
						&& widget.getMessage().getContents() instanceof TranslatableContents text
						&& text.getKey().equals(key)) {
					return new int[] { widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2 };
				}
			}
			return null;
		});
		test.check(at != null, "no button " + key);
		test.input.clickAt(at[0], at[1]);
	}

	private static CommunityTerminalPart terminal(MinecraftServer server) {
		return (CommunityTerminalPart) PartRig.part(server);
	}

	private static SecurityStationBlockEntity station(MinecraftServer server) {
		return (SecurityStationBlockEntity) server.overworld().getBlockEntity(STATION);
	}

	/** One tick of a full log with the same search as the tick before. */
	private static long searchBytes() {
		LogList log = new LogList(0, 0, 150, 4);
		List<LogEntry<AEKey>> lines = new ArrayList<>();
		for (int i = 0; i < 200; i++) {
			lines.add(LogEntry.move(i, new UUID(0, i), i % 2 == 0 ? "Alex" : "Steve", LogEntry.Action.TAKE,
					AEItemKey.of(Items.IRON_INGOT), 1));
		}
		log.update(lines, "alex");
		if (log.size() != 100) {
			throw new AssertionError("the search found " + log.size() + " lines");
		}
		return PerfMeter.bytes(() -> log.update(lines, "alex"));
	}
}
