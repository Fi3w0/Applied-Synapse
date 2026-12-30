package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.util.Platform;

/**
 * A Harvesting Plane on the last block of its chunk, whose wheat and trees grow in the next one, far from all
 * other tests on chunk tickets of its own: either chunk can go while the other stays. Above the plane are a
 * drive, power and the access point a ring can be linked to. It can count what it holds, wherever that is.
 */
final class FarmSite {
	private static final int Y = 64;
	private static final int TRUNK = 4;
	/** What must stay the same, but for wheat and trees the test plants itself. */
	static final Item[] ITEMS = { Items.WHEAT, Items.OAK_LOG, Items.COBBLESTONE, Items.ARROW, Items.FIREWORK_ROCKET,
			Items.TOTEM_OF_UNDYING, Items.MUSHROOM_STEW };

	final ServerLevel level;
	final Map<Item, Integer> pocket = new TreeMap<>((a, b) -> Integer.compare(Item.getId(a), Item.getId(b)));
	final BlockPos cable;
	final BlockPos drive;
	final BlockPos power;
	final BlockPos accessPoint;
	private final BlockPos front;
	private final ChunkPos home;
	private final ChunkPos field;
	/** The radius of the ticket each chunk has now, or -1. */
	private int homeTicket = -1;
	private int fieldTicket = -1;

	FarmSite(ServerLevel level, int number) {
		this.level = level;
		home = new ChunkPos(3000 + 32 * number, 4000);
		field = new ChunkPos(home.x() + 1, home.z());
		cable = new BlockPos(home.getMaxBlockX(), Y, home.getMinBlockZ() + 8);
		drive = cable.above();
		power = drive.above();
		accessPoint = power.above();
		front = cable.east();
	}

	/** @param radius 2 to have it tick, 0 to have it loaded and nothing beside it, -1 to let go of it */
	void loadHome(int radius) {
		homeTicket = ticket(home, homeTicket, radius);
	}

	void loadField(int radius) {
		fieldTicket = ticket(field, fieldTicket, radius);
	}

	private int ticket(ChunkPos pos, int before, int now) {
		if (now >= 0 && now != before) {
			level.getChunkSource().addTicketWithRadius(TicketType.FORCED, pos, now);
		}
		if (before >= 0 && now != before) {
			level.getChunkSource().removeTicketWithRadius(TicketType.FORCED, pos, before);
		}
		return now;
	}

	boolean isGone() {
		return level.getChunkSource().getChunkNow(home.x(), home.z()) == null
				&& level.getChunkSource().getChunkNow(field.x(), field.z()) == null;
	}

	boolean isComplete() {
		return Platform.areBlockEntitiesTicking(level, cable) && Platform.areBlockEntitiesTicking(level, front)
				&& level.areEntitiesLoaded(home.pack()) && level.areEntitiesLoaded(field.pack());
	}

	void build() {
		loadHome(2);
		loadField(2);
		level.getChunk(home.x(), home.z());
		level.getChunk(field.x(), field.z());
		repair();
	}

	/** Puts back every block of the network that is missing. */
	void repair() {
		if (level.getBlockEntity(drive) == null) {
			set(drive, AEBlocks.DRIVE.block().defaultBlockState());
		}
		if (level.getBlockEntity(accessPoint) == null) {
			set(accessPoint, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
					.setValue(BlockStateProperties.FACING, Direction.UP));
		}
		set(power, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		if (PartHelper.getPart(level, cable, null) == null) {
			PartHelper.setPart(level, cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		}
		if (plane() == null) {
			PartHelper.setPart(level, cable, Direction.EAST, null, FarmingContent.plane.get());
			modules(true, true, true);
		}
	}

	void modules(boolean trees, boolean crops, boolean replant) {
		var upgrades = plane().getUpgrades();
		upgrades.clear();
		upgrades.addItems(new ItemStack(FarmingContent.rangeCard.get(), 2));
		upgrades.addItems(AEItems.SPEED_CARD.stack(1));
		if (trees) {
			upgrades.addItems(new ItemStack(FarmingContent.treeFellerModule.get()));
		}
		if (crops) {
			upgrades.addItems(new ItemStack(FarmingContent.cropHarvesterModule.get()));
		}
		if (replant) {
			upgrades.addItems(new ItemStack(FarmingContent.replantModule.get()));
		}
	}

	HarvestPlanePart plane() {
		return PartHelper.getPart(level, cable, Direction.EAST) instanceof HarvestPlanePart plane ? plane : null;
	}

	DriveBlockEntity drive() {
		return level.getBlockEntity(drive) instanceof DriveBlockEntity found ? found : null;
	}

	/** The network, or null while there is no plane on it. */
	IGrid grid() {
		return plane() == null ? null : plane().getMainNode().getGrid();
	}

	void set(BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_ALL);
	}

	/** Not in the first row: a block on the edge of its chunk is only taken while the chunk beside it is there. */
	List<BlockPos> beds() {
		List<BlockPos> beds = new ArrayList<>();
		for (int z = -2; z <= 2; z++) {
			beds.add(front.offset(1, 0, z));
			beds.add(front.offset(2, 0, z));
		}
		return beds;
	}

	/** Wheat of this age in every bed. Returns how many of them did not hold a plant before. */
	int plant(int age) {
		int planted = 0;
		for (BlockPos bed : beds()) {
			planted += level.getBlockState(bed).is(Blocks.WHEAT) ? 0 : 1;
			set(bed.below(), FarmingTestRig.farmland());
			set(bed, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age));
		}
		return planted;
	}

	long wheat(boolean ripe) {
		return beds().stream().map(level::getBlockState).filter(state -> state.is(Blocks.WHEAT)
				&& (state.getValue(CropBlock.AGE) == CropBlock.MAX_AGE) == ripe).count();
	}

	private List<BlockPos> trunks() {
		List<BlockPos> logs = new ArrayList<>();
		for (int y = 0; y < TRUNK; y++) {
			logs.add(front.offset(4, y, -1));
			logs.add(front.offset(4, y, 1));
		}
		return logs;
	}

	/** Two trees where none of the last ones is left. Returns the logs they are made of. */
	int plantTrees() {
		if (trunks().stream().anyMatch(pos -> level.getBlockState(pos).is(Blocks.OAK_LOG))) {
			return 0;
		}
		for (BlockPos log : trunks()) {
			set(log, Blocks.OAK_LOG.defaultBlockState());
			if (log.getY() == Y) {
				set(log.below(), Blocks.DIRT.defaultBlockState());
			}
			if (log.getY() == Y + TRUNK - 1) {
				for (Direction side : Direction.Plane.HORIZONTAL) {
					set(log.relative(side), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
				}
			}
		}
		return trunks().size();
	}

	void reload(BlockPos pos) {
		BlockEntity old = level.getBlockEntity(pos);
		if (old == null) {
			return;
		}
		var saved = old.saveWithFullMetadata(level.registryAccess());
		old.onChunkUnloaded();
		level.removeBlockEntity(pos);
		level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess()));
	}

	List<ItemEntity> onTheGround() {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(cable).inflate(24), ItemEntity::isAlive);
	}

	/** There is no floor: dropped items stay in the air where they are. */
	void holdDrops() {
		for (ItemEntity entity : onTheGround()) {
			entity.setNoGravity(true);
			entity.setDeltaMovement(Vec3.ZERO);
		}
	}

	/** Every item in the drive, on the ground, in the pocket and on the player. */
	KeyCounter items(Player player) {
		KeyCounter all = new KeyCounter();
		pocket.forEach((item, amount) -> all.add(AEItemKey.of(item), amount));
		DriveBlockEntity found = drive();
		for (int slot = 0; found != null && slot < found.getCellCount(); slot++) {
			var cell = found.getOriginalCellInventory(slot);
			if (cell != null) {
				cell.getAvailableStacks(all);
			} else {
				ChaosSite.add(all, found.getInternalInventory().getStackInSlot(slot));
			}
		}
		onTheGround().forEach(entity -> ChaosSite.add(all, entity.getItem()));
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ChaosSite.add(all, player.getInventory().getItem(slot));
		}
		return all;
	}

	/** The same with what still grows. An eaten stew leaves its bowl, which counts for it. */
	Map<String, Long> count(Player player) {
		KeyCounter all = items(player);
		Map<String, Long> found = new TreeMap<>();
		for (Item item : ITEMS) {
			found.put(item.toString(), all.get(AEItemKey.of(item)));
		}
		found.merge(Items.WHEAT.toString(), wheat(true), Long::sum);
		found.merge(Items.OAK_LOG.toString(),
				trunks().stream().filter(pos -> level.getBlockState(pos).is(Blocks.OAK_LOG)).count(), Long::sum);
		found.merge(Items.MUSHROOM_STEW.toString(), all.get(AEItemKey.of(Items.BOWL)), Long::sum);
		return found;
	}

	/** Seeds and plants together. A harvest adds some and must never cost any. */
	long seeds(Player player) {
		return items(player).get(AEItemKey.of(Items.WHEAT_SEEDS)) + wheat(true) + wheat(false);
	}

	void clear() {
		onTheGround().forEach(ItemEntity::discard);
		for (BlockPos pos : BlockPos.betweenClosed(cable.offset(0, -1, -4), cable.offset(8, 6, 4))) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
		}
		onTheGround().forEach(ItemEntity::discard);
		loadHome(-1);
		loadField(-1);
	}
}
