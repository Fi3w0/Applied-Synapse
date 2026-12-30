package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import appeng.api.config.Settings;
import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.ViewItems;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;

/** Old saves and broken saved data: nothing is lost that could be kept, and nothing fails to load. */
final class ReloadDataTests {
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey DIRT = AEItemKey.of(Items.DIRT);
	/** Keys every block entity save carries; the rest is the block entity's own data. */
	private static final List<String> FRAME = List.of("id", "x", "y", "z", "components");

	/**
	 * Before fluid support the Stock Keeper saved its contents with item-only keys. Such a save
	 * must load the real items, not AE2's "missing content" placeholder.
	 */
	static void stockKeeperLegacyContents(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, StockContent.block.get());
		var level = helper.getLevel();
		var registries = level.registryAccess();
		StockKeeperBlockEntity keeper = helper.getBlockEntity(pos, StockKeeperBlockEntity.class);
		CompoundTag saved = keeper.saveWithFullMetadata(registries);
		saved.put("stored", legacyList(registries, STONE, 5));
		saved.put("outbox", legacyList(registries, DIRT, 3));

		var loaded = (StockKeeperBlockEntity) BlockEntity.loadStatic(keeper.getBlockPos(), keeper.getBlockState(),
				saved, registries);
		check(helper, loaded != null, "the legacy save did not load");
		check(helper, loaded.store().count(STONE) == 5,
				"legacy stored stone lost: " + loaded.store().entries());
		StoredContents dropped = loaded.collectComponents().get(StockContent.storedContents.get());
		check(helper, dropped != null && dropped.entries().contains(new StoredContents.Entry(DIRT, 3)),
				"legacy outbox dirt lost: " + (dropped == null ? "nothing" : dropped.entries()));
		helper.succeed();
	}

	/** A running craft whose save says only what went in: the nine ingots come back, once. */
	static void stockKeeperCraftWithGaps(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockCraftTests.slowKeeper(helper);
		StockKeeperBlockEntity[] loaded = new StockKeeperBlockEntity[1];
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> StockCraftTests.start(helper, keeper))
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, keeper.crafterBusy(), "not crafting");
					var level = helper.getLevel();
					BlockPos pos = keeper.getBlockPos();
					CompoundTag saved = keeper.saveWithFullMetadata(level.registryAccess());
					CompoundTag craft = saved.getCompoundOrEmpty("craft");
					List.of("outputs", "keep", "row", "progress", "duration").forEach(craft::remove);
					// No rule, so nothing is compressed again after the load.
					saved.remove("rules");
					level.removeBlockEntity(pos);
					loaded[0] = (StockKeeperBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), saved,
							level.registryAccess());
					level.setBlockEntity(loaded[0]);
				})
				.thenIdle(5)
				.thenWaitUntil(() -> ninetyIngots(helper, loaded[0]))
				.thenIdle(20)
				.thenExecute(() -> ninetyIngots(helper, loaded[0]))
				.thenSucceed();
	}

	private static void ninetyIngots(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		check(helper, keeper.node().isActive() && !keeper.crafterBusy(), "still busy or offline");
		long ingots = StockKeeperTests.stored(helper, keeper, AEItemKey.of(Items.IRON_INGOT));
		check(helper, ingots == 90, "ingots after the load: " + ingots);
	}

	/** The Holo Terminal's sort, view and item or fluid choice come back after a reload. */
	static void holoTerminalSettings(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, HoloContent.block.get());
		HoloTerminalBlockEntity holo = helper.getBlockEntity(pos, HoloTerminalBlockEntity.class);
		holo.getConfigManager().putSetting(Settings.SORT_BY, SortOrder.AMOUNT);
		holo.getConfigManager().putSetting(Settings.VIEW_MODE, ViewItems.CRAFTABLE);
		holo.getConfigManager().putSetting(Settings.SORT_DIRECTION, SortDir.DESCENDING);
		// Items off, not fluids: with nothing saved AE2 shows items only.
		holo.getKeyTypeSelection().setEnabled(AEKeyType.items(), false);
		var loaded = (HoloTerminalBlockEntity) ReloadBusTests.reload(helper, pos);
		var config = loaded.getConfigManager();
		check(helper, config.getSetting(Settings.SORT_BY) == SortOrder.AMOUNT
				&& config.getSetting(Settings.VIEW_MODE) == ViewItems.CRAFTABLE
				&& config.getSetting(Settings.SORT_DIRECTION) == SortDir.DESCENDING, "terminal settings lost on reload");
		check(helper, !loaded.getKeyTypeSelection().isEnabled(AEKeyType.items())
				&& loaded.getKeyTypeSelection().isEnabled(AEKeyType.fluids()), "item or fluid choice lost on reload");
		helper.succeed();
	}

	/** One contents entry as the first Stock Keeper wrote it: an item-only key. */
	private static ListTag legacyList(HolderLookup.Provider registries, AEItemKey key, long amount) {
		var ops = registries.createSerializationContext(NbtOps.INSTANCE);
		CompoundTag entry = new CompoundTag();
		entry.put("key", AEItemKey.CODEC.encodeStart(ops, key).getOrThrow());
		entry.putLong("amount", amount);
		ListTag list = new ListTag();
		list.add(entry);
		return list;
	}

	/**
	 * Every block entity and part of the mod loads from empty data and from data whose every
	 * value has the wrong type, and saves again. A load that throws would make
	 * Minecraft drop the block entity (for a cable bus: every part on it).
	 */
	static void emptyAndWrongData(GameTestHelper helper) {
		var level = helper.getLevel();
		var registries = level.registryAccess();
		List<String> failures = new ArrayList<>();
		BlockPos pos = new BlockPos(1, 1, 1);
		for (Block block : BuiltInRegistries.BLOCK) {
			if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(AppliedSynapse.MOD_ID)) {
				continue;
			}
			helper.setBlock(pos, block);
			BlockEntity be = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
			if (be == null) {
				continue;
			}
			CompoundTag full = be.saveWithFullMetadata(registries);
			for (Tag wrong : new Tag[] { null, StringTag.valueOf("x"), IntTag.valueOf(-7) }) {
				CompoundTag tag = full.copy();
				for (String key : List.copyOf(tag.keySet())) {
					if (!FRAME.contains(key)) {
						if (wrong == null) {
							tag.remove(key);
						} else {
							tag.put(key, wrong.copy());
						}
					}
				}
				try {
					BlockEntity loaded = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), tag, registries);
					if (loaded == null) {
						failures.add(block + " with " + wrong);
					} else {
						loaded.saveWithFullMetadata(registries);
					}
				} catch (RuntimeException e) {
					failures.add(block + " with " + wrong + ": " + e);
				}
			}
			helper.setBlock(pos, Blocks.AIR);
		}

		for (var item : BuiltInRegistries.ITEM) {
			if (!(item instanceof IPartItem<?> partItem)
					|| !BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(AppliedSynapse.MOD_ID)) {
				continue;
			}
			BlockPos abs = helper.absolutePos(pos);
			PartHelper.setPart(level, abs, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			IPart part = PartHelper.setPart(level, abs, Direction.UP, null, partItem);
			if (part == null) {
				failures.add(item + " could not be placed");
				continue;
			}
			var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
			part.writeToNBT(out);
			CompoundTag full = out.buildResult();
			for (Tag wrong : new Tag[] { null, StringTag.valueOf("x"), IntTag.valueOf(-7) }) {
				CompoundTag tag = full.copy();
				for (String key : List.copyOf(tag.keySet())) {
					if (wrong == null) {
						tag.remove(key);
					} else {
						tag.put(key, wrong.copy());
					}
				}
				try {
					part.readFromNBT(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
					part.writeToNBT(TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries));
				} catch (RuntimeException e) {
					failures.add(item + " with " + wrong + ": " + e);
				}
			}
			helper.setBlock(pos, Blocks.AIR);
		}
		check(helper, failures.isEmpty(), "bad data broke loading: " + failures);
		helper.succeed();
	}

	private ReloadDataTests() {
	}
}
