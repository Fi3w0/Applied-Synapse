package com.fiw.synapse.neoforge.clienttest;

import java.util.function.Predicate;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.card.RegulatorScreen;
import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.client.holo.HoloTerminalRenderer;
import com.fiw.synapse.client.integration.MapStatusLine;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.client.scanner.ScannerOutlines;
import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import appeng.client.gui.me.common.MEStorageScreen;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * Every device screen on a real dedicated server, where each packet is written out and read back; in a world of
 * its own Minecraft hands most of them over as they are. The player is an operator and sets the scene with
 * commands. A value counts only once the screen was closed and shows it again: this client keeps nothing.
 */
final class RemoteDevicesScenario implements ClientScenario {
	private static final BlockPos CABLE = PartRig.CABLE;
	private static final BlockPos STATION = CABLE.east();
	private static final int INGOT_SLOT = 9;

	@Override
	public String name() {
		return "remote_devices";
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
		RemoteScenario.join(test);
		scene(test);
		numbers(test);
		plainScreens(test);
		stockKeeper(test);
		craftingQueue(test);
		emitterTerminal(test);
		holoTerminal(test);
		heldCards(test);
		scanner(test);
		security(test);
	}

	static void scene(TestClient test) {
		command(test, "gamerule advance_time false");
		command(test, "fill -4 99 -3 5 99 5 minecraft:smooth_stone");
		look(test, 180, 35);
		block(test, CABLE.west(2), AEBlocks.CREATIVE_ENERGY_CELL.block(), "");
		block(test, CABLE.west(), AEBlocks.DRIVE.block(), "{inv:{item0:{id:\"" + id(AEItems.ITEM_CELL_64K) + "\",count:1}}}");
	}

	/** The screens with a number that other players see too. */
	private static void numbers(TestClient test) {
		look(test, 180, 35);
		for (DuoNumbers device : DuoNumbers.ALL) {
			part(test, device.part().get(), device.name().equals("regulator")
					? ",upgrades:[{Slot:0,id:\"" + id(CardContent.regulator.get()) + "\",count:1}]" : "");
			device.enter(test);
			device.set(test, "45");
			test.waitTicks(10);
			ScreenChecks.close(test);
			device.enter(test);
			test.waitClient(device.name() + ": 45 again",
					() -> ScreenChecks.fields(test).getFirst().getValue().equals("45"));
			test.screenshot(device.name());
			ScreenChecks.close(test);
		}
	}

	private static void plainScreens(TestClient test) {
		for (Item bus : new Item[] { BusContent.importBus.get(), BusContent.exportBus.get(), BusContent.storageBus.get() }) {
			part(test, bus, "");
			openAndClose(test, RuleBusScreen.class, BuiltInRegistries.ITEM.getKey(bus).getPath());
		}
		part(test, FarmingContent.plane.get(), "");
		openAndClose(test, HarvestPlaneScreen.class, "harvesting_plane");
	}

	private static void stockKeeper(TestClient test) {
		command(test, "item replace entity @s inventory.0 with minecraft:iron_ingot 64");
		block(test, CABLE, StockContent.block.get(), "");
		look(test, 180, 30);
		ScreenChecks.openByUse(test, StockKeeperScreen.class);
		clickInventory(test, INGOT_SLOT);
		clickSlot(test, 0);
		test.waitClient("a rule for iron", () -> keeper(test).getMenu().getSlot(0).getItem().is(Items.IRON_INGOT));
		clickInventory(test, INGOT_SLOT);
		PartScreenScenario.type(test, 0, "45");
		test.waitClient("the target from the server", () -> keeper(test).getMenu().target(0) == 45);
		ScreenChecks.close(test);
		ScreenChecks.openByUse(test, StockKeeperScreen.class);
		test.waitClient("the rule again", () -> keeper(test).getMenu().target(0) == 45
				&& keeper(test).getMenu().getSlot(0).getItem().is(Items.IRON_INGOT));
		test.screenshot("stock_keeper");
		ScreenChecks.close(test);
	}

	private static void craftingQueue(TestClient test) {
		part(test, AEParts.CRAFTING_TERMINAL.asItem(), "");
		String pattern = "{Slot:0,id:\"" + id(AEItems.PROCESSING_PATTERN) + "\",count:1,components:{"
				+ "\"ae2:encoded_processing_pattern\":{sparseInputs:[" + stack(Items.COBBLESTONE) + "],sparseOutputs:["
				+ stack(Items.GLASS) + "]}}}";
		block(test, CABLE.above(), AEBlocks.PATTERN_PROVIDER.block(), "{patterns:[" + pattern + "]}");
		block(test, STATION, CraftingQueueContent.block.get(), "");
		look(test, -153.4, 26.6);
		test.waitTicks(20);
		ScreenChecks.openByUse(test, CraftingQueueScreen.class);
		test.waitClient("glass to craft", () -> queue(test).getMenu().snapshot().get().craftables().size() == 1);
		ScreenChecks.clickPanel(test, 9 + 9, 34 + 9);
		PartScreenScenario.fill(test, 1, "12");
		ScreenChecks.press(test, "gui.applied_synapse.crafting_queue.enqueue");
		test.waitClient("a job of 12", () -> {
			var jobs = queue(test).getMenu().snapshot().get().queue();
			return jobs.size() == 1 && jobs.getFirst().amount() == 12;
		});
		test.waitTicks(15);
		test.input.move(1, 1);
		test.screenshot("crafting_queue");
		ScreenChecks.clickPanel(test, 180, 34 + 8);
		ScreenChecks.press(test, "gui.applied_synapse.crafting_queue.cancel");
		test.waitClient("the job gone", () -> queue(test).getMenu().snapshot().get().queue().isEmpty());
		ScreenChecks.close(test);
		air(test, CABLE.above());
		air(test, STATION);
	}

	private static void emitterTerminal(TestClient test) {
		command(test, "setblock " + at(CABLE) + " minecraft:air");
		command(test, "setblock " + at(CABLE) + " " + cable("south:{id:\"" + id(TerminalContent.emitterTerminal.get())
				+ "\"},north:{id:\"" + id(AEParts.LEVEL_EMITTER) + "\"}"));
		look(test, 180, 35);
		test.waitTicks(20);
		ScreenChecks.openByUse(test, EmitterTerminalScreen.class);
		test.waitClient("the emitter", () -> emitters(test).getMenu().snapshot().get().entries().size() == 1);
		ScreenChecks.clickPanel(test, 100, 38 + 9);
		test.waitTicks(5);
		PartScreenScenario.fill(test, 1, "Iron");
		PartScreenScenario.fill(test, 2, "45");
		ScreenChecks.press(test, "gui.applied_synapse.emitter_terminal.save");
		test.waitClient("the emitter changed", () -> {
			var row = emitters(test).getMenu().snapshot().get().entries().getFirst();
			return row.threshold() == 45 && row.customName().equals("Iron");
		});
		test.waitTicks(5);
		test.screenshot("emitter_terminal");
		ScreenChecks.close(test);
	}

	/** Items put in through its screen float over it, for a client that never saw the drive. */
	private static void holoTerminal(TestClient test) {
		block(test, CABLE, HoloContent.block.get(), "[facing=south]");
		look(test, 180, 30);
		test.waitTicks(20);
		ScreenChecks.openByUse(test, MEStorageScreen.class);
		test.client(() -> {
			var player = test.minecraft.player;
			Slot ingots = inventorySlot(test, INGOT_SLOT);
			test.minecraft.gameMode.handleContainerInput(player.containerMenu.containerId, ingots.index, 0,
					net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, player);
		});
		ScreenChecks.close(test);
		test.waitClient("the hologram", () -> test.minecraft.level.getBlockEntity(CABLE) instanceof HoloTerminalBlockEntity holo
				&& holo.preview().size() == 1);
		test.screenshot("holo_terminal");
		one(test, HoloTerminalRenderer.footer(1), "gui.applied_synapse.holo_terminal.one_type");
		one(test, MapStatusLine.problems("50%", 1), "integration.applied_synapse.minimap_one_problem", "50%");
	}

	/** One of a thing reads as one, not "1 types". */
	private static void one(TestClient test, Component shown, String key, Object... args) {
		test.check(net.minecraft.locale.Language.getInstance().has(key) && shown.getString().equals(I18n.get(key, args)), "for one: " + shown.getString());
	}

	private static void heldCards(TestClient test) {
		part(test, AEParts.ME_P2P_TUNNEL.asItem(), "");
		look(test, 180, -60);
		hold(test, P2PContent.managerCard.get(), "applied_synapse:p2p_binding=" + link());
		ScreenChecks.openByUse(test, P2PManagerScreen.class);
		test.waitClient("the tunnel", () -> ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get()
				.entries().size() == 1);
		ScreenChecks.clickPanel(test, 150, 38 + 9);
		PartScreenScenario.fill(test, 2, "BEEF");
		ScreenChecks.press(test, "gui.applied_synapse.p2p_manager.set_output");
		test.waitClient("an output", () -> ((P2PManagerScreen) test.minecraft.gui.screen()).getMenu().snapshot().get()
				.entries().getFirst().output());
		test.screenshot("p2p_manager");
		ScreenChecks.close(test);

		hold(test, FilterContent.item.get(), "");
		ScreenChecks.openByUse(test, RuleFilterScreen.class);
		PartScreenScenario.fill(test, 0, "#c:ingots");
		ScreenChecks.press(test, "+");
		test.waitClient("the rule on the card", () -> RuleFilterItem.filter(test.minecraft.player.getMainHandItem())
				.rules().size() == 1);
		test.waitTicks(5);
		test.screenshot("rule_filter");
		ScreenChecks.close(test);

		hold(test, CardContent.regulator.get(), "");
		ScreenChecks.openByUse(test, RegulatorScreen.class);
		PartScreenScenario.fill(test, 0, "12");
		test.waitClient("the limit on the card", () -> Integer.valueOf(12).equals(test.minecraft.player.getMainHandItem()
				.get(CardContent.regulatorLimit.get())));
		ScreenChecks.close(test);
	}

	/** Nine interfaces and no controller: none has a channel, and the server says where they are. */
	private static void scanner(TestClient test) {
		command(test, "fill 1 100 0 3 102 0 " + BuiltInRegistries.BLOCK.getKey(AEBlocks.INTERFACE.block()));
		look(test, 180, 0);
		hold(test, ScannerContent.scanner.get(), "applied_synapse:scanner_link=" + link()
				+ ",ae2:stored_energy=100000.0d");
		test.waitClient("outlines", () -> !ScannerOutlines.shown().isEmpty());
		test.screenshot("network_scanner");
		test.input.click(TestInput.RIGHT);
		test.waitTicks(20);
		test.screenshot("network_scanner_report");
		command(test, "fill 1 100 0 3 102 0 minecraft:air");
	}

	/** Placed by hand, so that it has an owner; then what goes in and out is in its log. */
	private static void security(TestClient test) {
		part(test, CommunityContent.item.get(), "");
		look(test, -153.4, 40);
		hold(test, SecurityContent.block.get(), "");
		test.input.click(TestInput.RIGHT);
		await(test, STATION, SecurityContent.block.get());
		hold(test, Items.AIR, "");
		look(test, -153.4, 26.6);
		test.waitTicks(20);
		ScreenChecks.openByUse(test, StationScreen.class);
		waitStation(test, "the station on guard", view -> view.status() == SecurityStationBlockEntity.Status.GUARDING
				&& view.owner().equals(test.minecraft.player.getGameProfile().name()));
		ScreenChecks.press(test, "gui.applied_synapse.security_station.lockdown_on");
		waitStation(test, "the network locked", view -> view.lockdown());
		test.waitTicks(10);
		test.screenshot("security_station");
		ScreenChecks.press(test, "gui.applied_synapse.security_station.lockdown_off");
		waitStation(test, "the network open", view -> !view.lockdown());
		ScreenChecks.close(test);

		look(test, 180, 35);
		ScreenChecks.openByUse(test, CommunityTerminalScreen.class);
		ScreenChecks.press(test, "gui.applied_synapse.community_terminal.log");
		test.waitClient("the log", () -> test.minecraft.gui.screen() instanceof CommunityLogScreen);
		test.waitTicks(10);
		test.screenshot("community_log");
		ScreenChecks.close(test);
	}

	static void waitStation(TestClient test, String what, Predicate<com.fiw.synapse.security.StationView> wanted) {
		test.waitClient(what, () -> wanted.test(((StationScreen) test.minecraft.gui.screen()).getMenu().view()));
	}

	private static void openAndClose(TestClient test, Class<? extends Screen> screen, String name) {
		ScreenChecks.openByUse(test, screen);
		ScreenChecks.shoot(test, name);
		ScreenChecks.close(test);
	}

	private static StockKeeperScreen keeper(TestClient test) {
		return (StockKeeperScreen) test.minecraft.gui.screen();
	}

	private static CraftingQueueScreen queue(TestClient test) {
		return (CraftingQueueScreen) test.minecraft.gui.screen();
	}

	private static EmitterTerminalScreen emitters(TestClient test) {
		return (EmitterTerminalScreen) test.minecraft.gui.screen();
	}

	private static Slot inventorySlot(TestClient test, int index) {
		return test.minecraft.player.containerMenu.slots.stream()
				.filter(slot -> slot.container == test.minecraft.player.getInventory() && slot.getContainerSlot() == index)
				.findFirst().orElseThrow();
	}

	private static void clickInventory(TestClient test, int index) {
		clickSlot(test, test.client(() -> inventorySlot(test, index).index));
	}

	private static void clickSlot(TestClient test, int index) {
		int[] spot = test.client(() -> {
			Slot slot = test.minecraft.player.containerMenu.getSlot(index);
			return new int[] { slot.x + 8, slot.y + 8 };
		});
		ScreenChecks.clickPanel(test, spot[0], spot[1]);
	}

	/** The part on the south side of the cable, with whatever was there gone. */
	static void part(TestClient test, ItemLike part, String more) {
		command(test, "setblock " + at(CABLE) + " minecraft:air");
		command(test, "setblock " + at(CABLE) + " " + cable("south:{id:\"" + id(part) + "\"" + more + "}"));
		await(test, CABLE, AEBlocks.CABLE_BUS.block());
		test.waitTicks(20);
	}

	private static String cable(String parts) {
		return BuiltInRegistries.BLOCK.getKey(AEBlocks.CABLE_BUS.block()) + "{cable:{id:\""
				+ id(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT)) + "\"}," + parts + "}";
	}

	private static void block(TestClient test, BlockPos pos, net.minecraft.world.level.block.Block block, String more) {
		command(test, "setblock " + at(pos) + " " + BuiltInRegistries.BLOCK.getKey(block) + more);
		await(test, pos, block);
		test.waitTicks(20);
	}

	private static void air(TestClient test, BlockPos pos) {
		block(test, pos, net.minecraft.world.level.block.Blocks.AIR, "");
	}

	private static void await(TestClient test, BlockPos pos, net.minecraft.world.level.block.Block block) {
		test.waitClient(BuiltInRegistries.BLOCK.getKey(block) + " at " + at(pos),
				() -> test.minecraft.level.getBlockState(pos).is(block));
	}

	static void hold(TestClient test, ItemLike item, String components) {
		command(test, "item replace entity @s weapon.mainhand with " + id(item)
				+ (components.isEmpty() ? "" : "[" + components + "]"));
		test.waitClient(id(item) + " in hand", () -> test.minecraft.player.getMainHandItem().is(item.asItem()));
	}

	static void look(TestClient test, double yaw, double pitch) {
		command(test, "tp @s 0.5 100 2.5 " + yaw + " " + pitch);
		test.waitTicks(10);
	}

	static void command(TestClient test, String command) {
		test.client(() -> test.minecraft.player.connection.sendCommand(command));
	}

	private static String stack(Item item) {
		return "{\"#t\":\"ae2:i\",id:\"" + id(item) + "\",\"#\":1L}";
	}

	private static String link() {
		return "{dimension:\"minecraft:overworld\",pos:[I;" + CABLE.getX() + "," + CABLE.getY() + "," + CABLE.getZ() + "]}";
	}

	private static String at(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	static String id(ItemLike item) {
		return BuiltInRegistries.ITEM.getKey(item.asItem()).toString();
	}
}
