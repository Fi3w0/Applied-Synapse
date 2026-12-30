package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.util.Platform;

/**
 * One of every device of ours with a screen, on a guarded network around a controller. It can break and replace
 * each, tell whether anything in it changed, and count every item in it and on its players.
 */
final class PlayersSite {
	/** How far up a player goes to be out of reach of everything. */
	static final double AWAY = 60;
	private static final BlockPos HUB = new BlockPos(4, 3, 4);
	private static final BlockPos DRIVE = HUB.below();
	private static final BlockPos NORTH = HUB.north();
	private static final BlockPos SOUTH = HUB.south();
	private static final List<BlockPos> CHESTS = List.of(NORTH.west(), NORTH.east(), NORTH.north());

	/** A device: its block, or its cable and the side it sits on. */
	enum Device {
		KEEPER(HUB.west(), null),
		QUEUE(HUB.east(), null),
		HOLO(HUB.east(2), null),
		STATION(HUB.west(2), null),
		IMPORT(NORTH, Direction.WEST),
		EXPORT(NORTH, Direction.EAST),
		STORAGE(NORTH, Direction.NORTH),
		EMITTERS(NORTH, Direction.UP),
		COMMUNITY(NORTH, Direction.DOWN),
		ANALOG(SOUTH, Direction.WEST),
		WATCHDOG(SOUTH, Direction.EAST),
		PLANE(SOUTH, Direction.SOUTH),
		TUNNEL(SOUTH, Direction.UP);

		final BlockPos pos;
		@Nullable
		final Direction side;

		Device(BlockPos pos, @Nullable Direction side) {
			this.pos = pos;
			this.side = side;
		}

		private Block block() {
			return switch (this) {
				case KEEPER -> StockContent.block.get();
				case QUEUE -> CraftingQueueContent.block.get();
				case HOLO -> HoloContent.block.get();
				case STATION -> SecurityContent.block.get();
				default -> throw new IllegalStateException(name());
			};
		}

		private ItemLike part() {
			return switch (this) {
				case IMPORT -> BusContent.importBus.get();
				case EXPORT -> BusContent.exportBus.get();
				case STORAGE -> BusContent.storageBus.get();
				case EMITTERS -> TerminalContent.emitterTerminal.get();
				case COMMUNITY -> CommunityContent.item.get();
				case ANALOG -> EmitterContent.item.get();
				case WATCHDOG -> WatchdogContent.item.get();
				case PLANE -> FarmingContent.plane.get();
				case TUNNEL -> AEParts.ITEM_P2P_TUNNEL.get();
				default -> throw new IllegalStateException(name());
			};
		}
	}

	final GameTestHelper helper;
	final ServerLevel level;
	final List<ServerPlayer> players = new ArrayList<>();

	PlayersSite(GameTestHelper helper) {
		this.helper = helper;
		level = helper.getLevel();
	}

	void build() {
		helper.setBlock(HUB, AEBlocks.CONTROLLER.block());
		helper.setBlock(HUB.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(DRIVE, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(DRIVE)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		for (BlockPos cable : List.of(NORTH, SOUTH)) {
			PartHelper.setPart(level, helper.absolutePos(cable), null, null,
					AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		}
		// Something to queue. There is no crafting CPU, so it waits and no item moves.
		helper.setBlock(SOUTH.below(), AEBlocks.PATTERN_PROVIDER.block());
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(SOUTH.below())).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(
						List.of(new GenericStack(AEItemKey.of(Items.GOLD_INGOT), 1)),
						List.of(new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1))));
		CHESTS.forEach(chest -> helper.setBlock(chest, Blocks.CHEST));
		for (Device device : Device.values()) {
			if (device != Device.STATION) {
				place(device);
			}
		}
	}

	void guard(Player owner) {
		place(Device.STATION);
		station().placedBy(owner);
	}

	SecurityStationBlockEntity station() {
		return (SecurityStationBlockEntity) at(Device.STATION);
	}

	/** The block entity or part that is there now. */
	Object at(Device device) {
		BlockPos pos = helper.absolutePos(device.pos);
		return device.side == null ? level.getBlockEntity(pos) : PartHelper.getPart(level, pos, device.side);
	}

	private void place(Device device) {
		if (device.side == null) {
			helper.setBlock(device.pos, device.block());
		} else {
			check(helper, PartHelper.setPart(level, helper.absolutePos(device.pos), device.side, null,
					(IPartItem<?>) device.part().asItem()) != null, device + " was not placed");
		}
	}

	/** Breaks a device as a player would and puts a new one in the same place, all in one moment. */
	void replace(Device device) {
		BlockPos pos = helper.absolutePos(device.pos);
		if (device.side == null) {
			level.destroyBlock(pos, true);
		} else {
			IPart part = (IPart) at(device);
			List<ItemStack> drops = new ArrayList<>();
			part.addAdditionalDrops(drops, false);
			part.clearContent();
			PartHelper.getPartHost(level, pos).removePart(part);
			Platform.spawnDrops(level, pos, drops);
		}
		place(device);
		// The dropped block is the one that stands there again.
		for (ItemEntity drop : drops()) {
			if (device.side == null && drop.getItem().is(device.block().asItem())) {
				level.getBlockEntity(pos).applyComponentsFromItemStack(drop.getItem());
				drop.discard();
			}
		}
	}

	/** A click on the device: with the hand it opens the screen, if the guard lets it. */
	BlockHitResult hit(Device device) {
		BlockPos pos = helper.absolutePos(device.pos);
		Direction side = device.side == null ? Direction.UP : device.side;
		return new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.41)), side, pos, false);
	}

	Vec3 beside() {
		return Vec3.atCenterOf(helper.absolutePos(HUB)).add(0, 2, 0);
	}

	/** There is no floor: dropped items stay in the air where they are. */
	void holdDrops() {
		for (ItemEntity drop : drops()) {
			drop.setNoGravity(true);
			drop.setDeltaMovement(Vec3.ZERO);
		}
	}

	List<ItemEntity> drops() {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(HUB)).inflate(12)
				.expandTowards(0, AWAY, 0), ItemEntity::isAlive);
	}

	/** Everything the devices and chests would save, to see whether something changed. */
	Map<String, CompoundTag> saved() {
		Map<String, CompoundTag> all = new TreeMap<>();
		for (BlockPos pos : BlockPos.betweenClosed(HUB.offset(-2, -1, -2), HUB.offset(2, 1, 2))) {
			BlockEntity block = level.getBlockEntity(helper.absolutePos(pos));
			if (block != null) {
				all.put(pos.toShortString(), block.saveWithFullMetadata(level.registryAccess()));
			}
		}
		return all;
	}

	/** Every item, without its data. Nine ingots and the block made of them count the same. */
	Map<String, Long> count() {
		KeyCounter all = new KeyCounter();
		for (ServerPlayer player : players) {
			hold(player).forEach(stack -> ChaosSite.add(all, stack));
		}
		drops().forEach(drop -> ChaosSite.add(all, drop.getItem()));
		for (BlockPos pos : CHESTS) {
			if (level.getBlockEntity(helper.absolutePos(pos)) instanceof Container chest) {
				stacks(chest).forEach(stack -> ChaosSite.add(all, stack));
			}
		}
		DriveBlockEntity.class.cast(helper.getBlockEntity(DRIVE)).getOriginalCellInventory(0).getAvailableStacks(all);
		StockKeeperBlockEntity keeper = (StockKeeperBlockEntity) at(Device.KEEPER);
		var contents = keeper.collectComponents().get(StockContent.storedContents.get());
		if (contents != null) {
			contents.entries().forEach(entry -> all.add(entry.key(), entry.amount()));
		}
		keeper.getUpgrades().forEach(stack -> ChaosSite.add(all, stack));
		for (Device device : Device.values()) {
			if (at(device) instanceof IPart part) {
				List<ItemStack> held = new ArrayList<>();
				part.addAdditionalDrops(held, false);
				held.forEach(stack -> ChaosSite.add(all, stack));
			}
		}
		Map<String, Long> found = new TreeMap<>();
		all.forEach(entry -> {
			Item item = ((AEItemKey) entry.getKey()).getItem();
			Item ingot = item == Items.IRON_BLOCK ? Items.IRON_INGOT : item == Items.GOLD_BLOCK ? Items.GOLD_INGOT : item;
			if (entry.getLongValue() != 0) {
				found.merge(ingot.toString(), (ingot == item ? 1 : 9) * entry.getLongValue(), Long::sum);
			}
		});
		return found;
	}

	static java.util.stream.Stream<ItemStack> stacks(Container container) {
		return java.util.stream.IntStream.range(0, container.getContainerSize()).mapToObj(container::getItem);
	}

	/** What a player has, the item on the mouse included. */
	static List<ItemStack> hold(ServerPlayer player) {
		List<ItemStack> all = new ArrayList<>();
		PlayersSite.stacks(player.getInventory()).forEach(all::add);
		all.add(player.containerMenu.getCarried());
		if (player.containerMenu != player.inventoryMenu) {
			all.add(player.inventoryMenu.getCarried());
		}
		return all;
	}

	/** What two counts of the items do not agree on. */
	static String differences(Map<String, Long> expected, Map<String, Long> now) {
		List<String> found = new ArrayList<>();
		Map<String, Long> all = new TreeMap<>(expected);
		all.putAll(now);
		for (String item : all.keySet()) {
			if (!expected.getOrDefault(item, 0L).equals(now.getOrDefault(item, 0L))) {
				found.add(item + " " + expected.get(item) + " became " + now.get(item));
			}
		}
		return found.toString();
	}
}
