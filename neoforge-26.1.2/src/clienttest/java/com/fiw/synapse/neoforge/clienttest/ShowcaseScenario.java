package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.plush.PufferfishPlushBlock;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import appeng.api.features.GridLinkables;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * Not a test: builds a superflat creative world with one powered station per feature, for the
 * owner to play in. Run with {@code scripts/clienttest showcase}; never part of "all".
 */
final class ShowcaseScenario implements ClientScenario {
	private static final String MOD = "applied_synapse";
	/** The first air block above the superflat ground. */
	private static final int Y = -60;
	private static final int STEP = 8;

	@Override
	public String name() {
		return "showcase";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		test.onServer(ShowcaseScenario::rules);
		test.onServer(ShowcaseScenario::build);
		test.waitTicks(100);
		test.onServer(ShowcaseScenario::fill);
		test.onServer(ShowcaseScenario::player);
		test.waitTicks(40);
		test.screenshot("overview");
		view(test, 42.0, 4.5, 152, 30);
		test.screenshot("showcase-emitter");
		view(test, 50.5, 6.5, 148, 25);
		test.screenshot("showcase-harvester");
		view(test, 4.5, 7.5, -140, 15);
	}

	private static void view(TestClient test, double x, double z, float yaw, float pitch) {
		test.onServer(server -> PartRig.player(server)
				.teleportTo(server.overworld(), x, Y, z, Set.of(), yaw, pitch, true));
		test.waitTicks(40);
	}

	static void rules(MinecraftServer server) {
		for (String command : List.of("gamerule advance_time false", "gamerule advance_weather false",
				"gamerule spawn_mobs false", "time set noon", "weather clear")) {
			run(server, command);
		}
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		chests(level);
		sign(server, 0, "Cofres:", "todos los items", "del mod");

		network(level, 1, Y);
		level.setBlockAndUpdate(at(1, 0, 0), StockContent.block.get().defaultBlockState());
		terminal(level, 1, Y);
		sign(server, 1, "Stock Keeper", "hierro: 100", "fabrica en bloques");

		bus(level, 2, BusContent.importBus, new ItemStack(Items.COBBLESTONE, 64));
		sign(server, 2, "Rule Import Bus", "pon un Rule", "Filter dentro");
		bus(level, 3, BusContent.exportBus, ItemStack.EMPTY);
		sign(server, 3, "Rule Export Bus", "pon un Rule", "Filter dentro");
		bus(level, 4, BusContent.storageBus, new ItemStack(Items.GOLD_INGOT, 64));
		sign(server, 4, "Rule Storage Bus", "cofre con oro");

		network(level, 5, Y);
		cable(level, at(5, 0, 0));
		part(level, at(5, 0, 0), Direction.SOUTH, EmitterContent.item);
		part(level, at(5, 0, 0), Direction.UP, WatchdogContent.item);
		// Emitter: dust and a lamp in front. Watchdog: a lamp on top, lit while a craft runs.
		level.setBlockAndUpdate(at(5, 0, 1), net.minecraft.world.level.block.Blocks.REDSTONE_WIRE.defaultBlockState());
		level.setBlockAndUpdate(at(5, 0, 2), net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState());
		level.setBlockAndUpdate(at(5, 1, 0), net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState());
		terminal(level, 5, Y);
		sign(server, 5, "Level Emitter", "hierro: redstone", "Watchdog arriba");

		crops(server, level, 6);
		sign(server, 6, "Harvesting Plane", "cultivos");
		tree(server, level, 7);
		sign(server, 7, "Harvesting Plane", "Tree Feller");

		network(level, 8, Y);
		level.setBlockAndUpdate(at(8, 0, 0), SecurityContent.block.get().defaultBlockState());
		((SecurityStationBlockEntity) level.getBlockEntity(at(8, 0, 0))).placedBy(PartRig.player(server));
		terminal(level, 8, Y);
		sign(server, 8, "Security", "Station");

		network(level, 9, Y);
		cable(level, at(9, 0, 0));
		part(level, at(9, 0, 0), Direction.SOUTH, CommunityContent.item);
		terminal(level, 9, Y);
		sign(server, 9, "Community", "Terminal");

		network(level, 10, Y);
		level.setBlockAndUpdate(at(10, 0, 0), HoloContent.block.get().defaultBlockState()
				.setValue(HoloTerminalBlock.FACING, Direction.SOUTH));
		level.setBlockAndUpdate(at(10, 1, 0), PlushContent.fi3w0Plush.get().defaultBlockState()
				.setValue(PufferfishPlushBlock.FACING, Direction.SOUTH));
		level.setBlockAndUpdate(at(10, 2, 0), PlushContent.pufferfishPlush.get().defaultBlockState()
				.setValue(PufferfishPlushBlock.FACING, Direction.SOUTH));
		sign(server, 10, "Holo Terminal", "y peluches");

		network(level, 11, Y);
		level.setBlockAndUpdate(at(11, 0, 0), PylonContent.block.get().defaultBlockState());
		BlockPos antenna = antenna();
		level.setBlockAndUpdate(antenna, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
				.setValue(BlockStateProperties.FACING, Direction.UP));
		((WirelessAccessPointBlockEntity) level.getBlockEntity(antenna)).getInternalInventory()
				.setItemDirect(0, AEItems.WIRELESS_BOOSTER.stack(64));
		sign(server, 11, "Charging Pylon", "carga el ME Ring", "Antena del anillo");

		network(level, 12, Y);
		cable(level, at(12, 0, 0));
		part(level, at(12, 0, 0), Direction.SOUTH, TerminalContent.emitterTerminal);
		part(level, at(12, 0, 0), Direction.UP, EmitterContent.item);
		terminal(level, 12, Y);
		sign(server, 12, "Emitter", "Terminal");

		network(level, 13, Y);
		level.setBlockAndUpdate(at(13, 0, 0), CraftingQueueContent.block.get().defaultBlockState());
		level.setBlockAndUpdate(at(13, 0, -1), AEBlocks.CRAFTING_STORAGE_64K.block().defaultBlockState());
		level.setBlockAndUpdate(at(13, 1, 0), AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
		level.setBlockAndUpdate(at(13, 2, 0), AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
		cable(level, at(13, 0, 1));
		part(level, at(13, 0, 1), Direction.SOUTH, AEParts.PATTERN_ENCODING_TERMINAL::asItem);
		sign(server, 13, "Crafting Queue", "codifica un", "patron primero");
	}

	/** The access point the ring in the hotbar is linked to; its boosters reach every station. */
	private static BlockPos antenna() {
		return at(11, 1, 0).west(2);
	}

	/** Linked, charged and with cards: only wearing it is left to the owner. */
	private static ItemStack ring(MinecraftServer server) {
		ItemStack ring = new ItemStack(RingContent.ring.get());
		GridLinkables.get(ring.getItem()).link(ring, GlobalPos.of(server.overworld().dimension(), antenna()));
		for (RingCard card : List.of(RingCard.HUD, RingCard.AUTO_FEED, RingCard.QUICK_DEPOSIT)) {
			MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(card)));
		}
		((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
		return ring;
	}

	private static void chests(ServerLevel level) {
		List<Item> items = BuiltInRegistries.ITEM.stream()
				.filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(MOD)
						&& !BuiltInRegistries.ITEM.getKey(item).getPath().equals("decompression_pattern"))
				.toList();
		for (int i = 0; i < items.size(); i++) {
			BlockPos pos = at(0, 0, 0).east(i / 27);
			if (i % 27 == 0) {
				level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
			}
			Item item = items.get(i);
			((Container) level.getBlockEntity(pos)).setItem(i % 27,
					new ItemStack(item, Math.min(16, item.getDefaultMaxStackSize())));
		}
	}

	/** Creative cell and drive west of the station. */
	static void network(ServerLevel level, int station, int y) {
		BlockPos base = new BlockPos(station * STEP, y, 0);
		level.setBlockAndUpdate(base.west(2), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(base.west(), AEBlocks.DRIVE.block().defaultBlockState());
		((DriveBlockEntity) level.getBlockEntity(base.west())).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
	}

	/** A crafting terminal one block east, to see the station's network. */
	private static void terminal(ServerLevel level, int station, int y) {
		BlockPos pos = new BlockPos(station * STEP + 1, y, 0);
		cable(level, pos);
		part(level, pos, Direction.SOUTH, AEParts.CRAFTING_TERMINAL::asItem);
	}

	private static void bus(ServerLevel level, int station, Supplier<? extends Item> bus, ItemStack contents) {
		network(level, station, Y);
		cable(level, at(station, 0, 0));
		part(level, at(station, 0, 0), Direction.UP, bus);
		level.setBlockAndUpdate(at(station, 1, 0), net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
		((Container) level.getBlockEntity(at(station, 1, 0))).setItem(0, contents);
		terminal(level, station, Y);
	}

	static void crops(MinecraftServer server, ServerLevel level, int station) {
		int x = station * STEP;
		run(server, "fill %d %d 1 %d %d 3 farmland[moisture=7]".formatted(x - 1, Y - 1, x + 1, Y - 1));
		run(server, "fill %d %d 1 %d %d 3 wheat[age=7]".formatted(x - 1, Y, x + 1, Y));
		network(level, station, Y + 1);
		cable(level, new BlockPos(x, Y + 1, 0));
		cable(level, new BlockPos(x, Y + 1, 1));
		cable(level, new BlockPos(x, Y + 1, 2));
		plane(level, new BlockPos(x, Y + 1, 2), Direction.DOWN, FarmingContent.cropHarvesterModule.get());
		terminal(level, station, Y + 1);
	}

	private static void tree(MinecraftServer server, ServerLevel level, int station) {
		int x = station * STEP;
		run(server, "fill %d %d 2 %d %d 4 oak_leaves[distance=1]".formatted(x - 1, Y + 3, x + 1, Y + 5));
		run(server, "setblock %d %d 3 dirt".formatted(x, Y - 1));
		network(level, station, Y);
		cable(level, at(station, 0, 0));
		cable(level, at(station, 0, 1));
		run(server, "fill %d %d 3 %d %d 3 oak_log".formatted(x, Y, x, Y + 4));
		plane(level, at(station, 0, 1), Direction.SOUTH, FarmingContent.treeFellerModule.get());
		terminal(level, station, Y);
	}

	static void plane(ServerLevel level, BlockPos pos, Direction side, Item module) {
		IPart placed = part(level, pos, side, () -> FarmingContent.plane.get().asItem());
		var upgrades = ((IUpgradeableObject) placed).getUpgrades();
		upgrades.addItems(new ItemStack(module));
		upgrades.addItems(new ItemStack(FarmingContent.rangeCard.get()));
		upgrades.addItems(AEItems.SPEED_CARD.stack());
		if (module == FarmingContent.cropHarvesterModule.get()) {
			upgrades.addItems(new ItemStack(FarmingContent.replantModule.get()));
		}
	}

	static void cable(ServerLevel level, BlockPos pos) {
		PartHelper.setPart(level, pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
	}

	private static IPart part(ServerLevel level, BlockPos pos, Direction side, Supplier<? extends Item> item) {
		PartHelper.setPart(level, pos, side, null, (IPartItem<?>) item.get());
		return ((IPartHost) level.getBlockEntity(pos)).getPart(side);
	}

	private static void fill(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (int station = 1; station <= 13; station++) {
			if (level.getBlockEntity(at(station, 0, 0).west()) instanceof DriveBlockEntity drive
					&& drive.getMainNode().getGrid() != null) {
				var storage = drive.getMainNode().getGrid().getStorageService().getInventory();
				for (Item item : List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.OAK_LOG,
						Items.COBBLESTONE, Items.REDSTONE)) {
					storage.insert(AEItemKey.of(item), 640, Actionable.MODULATE, IActionSource.empty());
				}
				storage.insert(AEItemKey.of(AEItems.BLANK_PATTERN.asItem()), 32, Actionable.MODULATE,
						IActionSource.empty());
			}
		}
		if (level.getBlockEntity(at(1, 0, 0)) instanceof StockKeeperBlockEntity keeper) {
			keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
			keeper.setRuleTarget(0, 100);
			keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack(2));
		}
		if (level.getBlockEntity(at(5, 0, 0)) instanceof IPartHost host
				&& host.getPart(Direction.SOUTH) instanceof AnalogLevelEmitterPart emitter) {
			emitter.getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1));
			emitter.setBounds(0, 1280);
		}
		if (level.getBlockEntity(at(9, 0, 0)) instanceof IPartHost host
				&& host.getPart(Direction.SOUTH) instanceof CommunityTerminalPart community) {
			community.publicConfig().setStack(0, new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1));
			community.publicConfig().setStack(1, new GenericStack(AEItemKey.of(Items.GOLD_INGOT), 1));
		}
	}

	private static void player(MinecraftServer server) {
		ServerPlayer player = PartRig.player(server);
		player.setGameMode(GameType.CREATIVE);
		List<String> hotbar = List.of("me_ring", "rule_filter", "regulator_card", "p2p_manager_card",
				"network_scanner", "anchor_checker");
		for (int slot = 0; slot < hotbar.size(); slot++) {
			String path = hotbar.get(slot);
			Item item = BuiltInRegistries.ITEM.stream()
					.filter(found -> BuiltInRegistries.ITEM.getKey(found).toString().equals(MOD + ":" + path))
					.findFirst().orElseThrow(() -> new AssertionError("no item " + path));
			player.getInventory().setItem(slot, new ItemStack(item));
		}
		player.getInventory().setItem(0, ring(server));
		player.getInventory().setItem(7, AEItems.MEMORY_CARD.stack());
		player.getInventory().setItem(8, AEItems.CERTUS_QUARTZ_WRENCH.stack());
		run(server, "setworldspawn 4 %d 6".formatted(Y));
		player.teleportTo(server.overworld(), 4.5, Y, 7.5, Set.of(), -140.0F, 15.0F, true);
	}

	private static void sign(MinecraftServer server, int station, String... lines) {
		StringBuilder messages = new StringBuilder();
		for (int i = 0; i < 4; i++) {
			messages.append(i == 0 ? "" : ",").append('"').append(i < lines.length ? lines[i] : "").append('"');
		}
		run(server, "setblock %d %d 5 oak_sign[rotation=0]{front_text:{messages:[%s]}}"
				.formatted(station * STEP, Y, messages));
	}

	private static BlockPos at(int station, int up, int south) {
		return new BlockPos(station * STEP, Y + up, south);
	}

	private static void run(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}
}
