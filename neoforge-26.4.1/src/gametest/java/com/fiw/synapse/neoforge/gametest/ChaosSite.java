package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleIOBusPart;
import com.fiw.synapse.encrypted.EncryptedCellInventory;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.StorageCell;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.util.Platform;

/**
 * A network far from all other tests, on chunk tickets of its own so that its chunks really unload: a Stock
 * Keeper and four Rule buses with chests, a furnace output and a dispenser beside a drive, and three chunks away
 * another drive and a Rule Storage Bus that faces the next chunk. It can count every item in it, wherever that is.
 */
final class ChaosSite {
	static final Item[] ITEMS = { Items.IRON_INGOT, Items.GOLD_INGOT, Items.COBBLESTONE };
	private static final int Y = 64;
	/** Chunks between the two halves, which load and unload apart from each other. */
	private static final int FAR = 3;

	/** A Rule bus: where its cable is, its side, and what it faces. */
	enum Bus {
		IMPORT(0, Direction.UP, Blocks.CHEST),
		EXPORT(0, Direction.DOWN, Blocks.CHEST),
		STORAGE(16 * FAR - 1, Direction.EAST, Blocks.BARREL),
		OUTPUT(2, Direction.UP, Blocks.FURNACE),
		REGULATED(2, Direction.DOWN, Blocks.DISPENSER);

		final int cable;
		final Direction side;
		final Block faced;

		Bus(int cable, Direction side, Block faced) {
			this.cable = cable;
			this.side = side;
			this.faced = faced;
		}

		private IPartItem<?> item() {
			return switch (this) {
				case IMPORT, OUTPUT -> BusContent.importBus.get();
				case EXPORT, REGULATED -> BusContent.exportBus.get();
				case STORAGE -> BusContent.storageBus.get();
			};
		}
	}

	final ServerLevel level;
	/** Items picked up from the ground or taken out by hand, to be given back somewhere. */
	final Map<Item, Integer> pocket = new TreeMap<>((a, b) -> Integer.compare(Item.getId(a), Item.getId(b)));
	final BlockPos power;
	final BlockPos nearDrive;
	final BlockPos keeperPos;
	final BlockPos farDrive;
	/** The ninth device of a network without a controller: with it no device has a channel. */
	final BlockPos ninth;
	/** A Security Station goes here. With its owner's station the encrypted cell in the first drive opens. */
	final BlockPos station;
	private final BlockPos cable;
	private final ChunkPos home;
	private final ChunkPos far;
	private boolean homeLoaded;
	private boolean farLoaded;

	ChaosSite(ServerLevel level, int number) {
		this.level = level;
		home = new ChunkPos(3000 + 32 * number, 3000);
		far = new ChunkPos(home.x() + FAR, home.z());
		// The cable stands on the edge of its chunk, the power and the first drive in the one before it.
		cable = new BlockPos(home.getMinBlockX(), Y, home.getMinBlockZ() + 8);
		nearDrive = cable.west();
		power = nearDrive.west();
		keeperPos = cable.east();
		ninth = keeperPos.south();
		station = keeperPos.above();
		farDrive = new BlockPos(far.getMinBlockX() + 4, Y, cable.getZ());
	}

	void loadHome(boolean load) {
		if (load != homeLoaded) {
			homeLoaded = load;
			ticket(home, 2, load);
		}
	}

	/**
	 * Takes the far drive off the network, or puts it back. Minecraft forgets changes in a chunk that waits to
	 * unload, and AE2 lets others take from a drive in it: that is AE2's own, not what is tested here.
	 */
	void connectFarDrive(boolean connect) {
		if (connect) {
			placeCable(farDrive.west());
		} else {
			level.removeBlock(farDrive.west(), false);
		}
	}

	boolean isHomeLoaded() {
		return homeLoaded;
	}

	void loadFar(boolean load) {
		if (load != farLoaded) {
			farLoaded = load;
			ticket(far, 2, load);
		}
	}

	private void ticket(ChunkPos pos, int radius, boolean add) {
		if (add) {
			level.getChunkSource().addTicketWithRadius(TicketType.FORCED, pos, radius);
		} else {
			level.getChunkSource().removeTicketWithRadius(TicketType.FORCED, pos, radius);
		}
	}

	/** Whether every half that was let go is out of the world. */
	boolean isGone() {
		return (homeLoaded || isGone(home)) && (farLoaded || isGone(far));
	}

	private boolean isGone(ChunkPos pos) {
		return level.getChunkSource().getChunkNow(pos.x(), pos.z()) == null;
	}

	/** Every block entity ticks and dropped items are back, so everything can be counted. */
	boolean isComplete() {
		return Platform.areBlockEntitiesTicking(level, power) && Platform.areBlockEntitiesTicking(level, cable)
				&& Platform.areBlockEntitiesTicking(level, farDrive)
				&& Platform.areBlockEntitiesTicking(level, cable(Bus.STORAGE)) && level.areEntitiesLoaded(home.pack())
				&& level.areEntitiesLoaded(new ChunkPos(home.x() - 1, home.z()).pack())
				&& level.areEntitiesLoaded(far.pack());
	}

	void build() {
		loadHome(true);
		loadFar(true);
		for (int x = home.x() - 2; x <= far.x() + 1; x++) {
			for (int z = home.z() - 1; z <= home.z() + 1; z++) {
				level.getChunk(x, z);
			}
		}
		set(power, AEBlocks.CREATIVE_ENERGY_CELL.block());
		set(nearDrive, AEBlocks.DRIVE.block());
		set(farDrive, AEBlocks.DRIVE.block());
		set(keeperPos, StockContent.block.get());
		set(keeperPos.below(), Blocks.BARREL);
		keeper().getUpgrades().addItems(AEItems.SPEED_CARD.stack(4));
		for (int x = keeperPos.getX() + 1; x < farDrive.getX(); x++) {
			placeCable(new BlockPos(x, Y, cable.getZ()));
		}
		placeCable(cable);
		for (Bus bus : Bus.values()) {
			set(faced(bus), bus.faced);
			place(bus);
		}
		drive(nearDrive).getInternalInventory().setItemDirect(0, cell(7500, 200));
		drive(nearDrive).getInternalInventory().setItemDirect(1, EncryptedCellItem.seal(cell(7000, 100)));
		drive(farDrive).getInternalInventory().setItemDirect(0, cell(7300, 300));
	}

	/** A nearly full 1k cell. */
	private static ItemStack cell(long cobble, long iron) {
		ItemStack stack = AEItems.ITEM_CELL_1K.stack();
		var cell = StorageCells.getCellInventory(stack, null);
		cell.insert(AEItemKey.of(Items.COBBLESTONE), cobble, Actionable.MODULATE, IActionSource.empty());
		cell.insert(AEItemKey.of(Items.IRON_INGOT), iron, Actionable.MODULATE, IActionSource.empty());
		return stack;
	}

	void set(BlockPos pos, Block block) {
		level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
	}

	private void placeCable(BlockPos pos) {
		PartHelper.setPart(level, pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
	}

	BlockPos cable(Bus bus) {
		// The storage bus sits beside the line: what it faces must not be the next cable.
		return bus == Bus.STORAGE ? cable.east(bus.cable).south() : cable.east(bus.cable);
	}

	BlockPos faced(Bus bus) {
		return cable(bus).relative(bus.side);
	}

	/** Puts a missing bus, and its cable, back in place. True when it was missing. */
	boolean place(Bus bus) {
		if (PartHelper.getPart(level, cable(bus), null) == null) {
			placeCable(cable(bus));
		}
		return PartHelper.getPart(level, cable(bus), bus.side) == null
				&& PartHelper.setPart(level, cable(bus), bus.side, null, bus.item()) != null;
	}

	@Nullable
	IPart part(Bus bus) {
		return PartHelper.getPart(level, cable(bus), bus.side);
	}

	StockKeeperBlockEntity keeper() {
		return level.getBlockEntity(keeperPos) instanceof StockKeeperBlockEntity keeper ? keeper : null;
	}

	DriveBlockEntity drive(BlockPos pos) {
		return level.getBlockEntity(pos) instanceof DriveBlockEntity drive ? drive : null;
	}

	List<BlockPos> containers() {
		List<BlockPos> found = new ArrayList<>();
		for (Bus bus : Bus.values()) {
			found.add(faced(bus));
		}
		found.add(keeperPos.below());
		return found;
	}

	/** Saved, dropped and loaded again, as in a chunk that unloads and comes straight back. */
	void reload(BlockPos pos) {
		BlockEntity old = level.getBlockEntity(pos);
		if (old == null) {
			return;
		}
		var registries = level.registryAccess();
		var saved = old.saveWithFullMetadata(registries);
		old.onChunkUnloaded();
		level.removeBlockEntity(pos);
		level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries));
	}

	List<ItemEntity> onTheGround() {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(cable).inflate(12)
				.minmax(new AABB(farDrive).inflate(12)), ItemEntity::isAlive);
	}

	/** There is no floor: dropped items stay in the air where they are. */
	void holdDrops() {
		for (ItemEntity entity : onTheGround()) {
			entity.setNoGravity(true);
			entity.setDeltaMovement(Vec3.ZERO);
		}
	}

	/** All items of the site. Nine ingots and the block made of them count the same. */
	Map<String, Long> count() {
		KeyCounter all = new KeyCounter();
		pocket.forEach((item, amount) -> all.add(AEItemKey.of(item), amount));
		for (BlockPos pos : containers()) {
			if (level.getBlockEntity(pos) instanceof Container container) {
				for (int slot = 0; slot < container.getContainerSize(); slot++) {
					add(all, container.getItem(slot));
				}
			}
		}
		for (BlockPos pos : List.of(nearDrive, farDrive)) {
			DriveBlockEntity drive = drive(pos);
			for (int slot = 0; drive != null && slot < drive.getCellCount(); slot++) {
				var cell = drive.getOriginalCellInventory(slot);
				if (cell instanceof EncryptedCellInventory locked) {
					sealed(locked).getAvailableStacks(all);
				} else if (cell != null) {
					cell.getAvailableStacks(all);
				} else {
					// A drive opens its cells on its first tick.
					add(all, drive.getInternalInventory().getStackInSlot(slot));
				}
			}
		}
		if (keeper() != null) {
			add(all, keeper().collectComponents().get(StockContent.storedContents.get()));
		}
		for (Bus bus : Bus.values()) {
			if (part(bus) instanceof RuleIOBusPart io) {
				List<ItemStack> held = new ArrayList<>();
				io.addAdditionalDrops(held, false);
				held.forEach(stack -> add(all, stack));
			}
		}
		onTheGround().forEach(entity -> add(all, entity.getItem()));

		Map<String, Long> found = new TreeMap<>();
		for (Item item : ITEMS) {
			found.put(item.toString(), all.get(AEItemKey.of(item)));
		}
		found.merge(Items.IRON_INGOT.toString(), 9 * all.get(AEItemKey.of(Items.IRON_BLOCK)), Long::sum);
		return found;
	}

	/** What is in an encrypted cell, open or not, without making it save itself. */
	private static StorageCell sealed(EncryptedCellInventory cell) {
		try {
			var field = EncryptedCellInventory.class.getDeclaredField("sealed");
			field.setAccessible(true);
			return (StorageCell) field.get(cell);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void add(KeyCounter all, @Nullable StoredContents contents) {
		if (contents != null) {
			contents.entries().forEach(entry -> all.add(entry.key(), entry.amount()));
		}
	}

	static void add(KeyCounter all, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		all.add((AEKey) AEItemKey.of(stack), stack.getCount());
		add(all, stack.get(StockContent.storedContents.get()));
		var inner = stack.get(EncryptedContent.sealedCell.get());
		var cell = StorageCells.getCellInventory(inner == null ? stack : inner.create(), null);
		if (cell != null) {
			cell.getAvailableStacks(all);
		}
	}

	/** Takes the test area out of the world again. */
	void clear() {
		onTheGround().forEach(ItemEntity::discard);
		int silent = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS;
		for (int x = power.getX(); x <= farDrive.getX(); x++) {
			for (int y = Y - 1; y <= Y + 1; y++) {
				for (int z = -1; z <= 1; z++) {
					level.setBlock(new BlockPos(x, y, cable.getZ() + z), Blocks.AIR.defaultBlockState(), silent);
				}
			}
		}
		onTheGround().forEach(ItemEntity::discard);
		loadHome(false);
		loadFar(false);
	}
}
