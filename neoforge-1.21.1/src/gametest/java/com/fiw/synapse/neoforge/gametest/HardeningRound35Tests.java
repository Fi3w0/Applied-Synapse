package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.grid;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.stored;

import java.util.List;
import java.util.UUID;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Hardening round 35: a craft ordered from AE2, outgoing items, settings, owners and stations across a load. */
final class HardeningRound35Tests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey GLASS = AEItemKey.of(Items.GLASS);
	private static final int WANTED = 4;

	/**
	 * Cobblestone to stone to glass, in machines that take their time. While the job waits for its stone,
	 * AE2 does not count the glass as requested, and a second CPU is free: the keeper must not order the
	 * glass again, nor after it was loaded in the middle of the job.
	 */
	static void longCraftIsOrderedOnce(GameTestHelper helper) {
		StockKeeperBlockEntity[] keeper = { buildNetwork(helper) };
		helper.setBlock(KEEPER.north(), AEBlocks.CRAFTING_STORAGE_64K.block());
		BlockPos provider = KEEPER.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(provider.south(), Blocks.CHEST);
		var patterns = PatternProviderBlockEntity.class.cast(helper.getBlockEntity(provider)).getLogic().getPatternInv();
		patterns.addItems(PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(COBBLE, 1)),
				List.of(new GenericStack(STONE, 1))));
		patterns.addItems(PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(STONE, 1)),
				List.of(new GenericStack(GLASS, 1))));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, grid(helper, keeper[0]).getCraftingService().getCpus().size() == 2, "not two CPUs");
					insert(helper, keeper[0], COBBLE, 64);
					keeper[0].setRuleKey(0, GLASS);
					keeper[0].setRuleTarget(0, WANTED);
					keeper[0].setRuleOptions(0, RuleOptions.NONE.withCraft(true));
				})
				.thenWaitUntil(() -> {
					keeper[0].runRules();
					check(helper, jobs(helper, keeper[0]) > 0, "no job");
				})
				.thenExecuteFor(60, () -> {
					keeper[0].runRules();
					check(helper, jobs(helper, keeper[0]) == 1, "ordered again while the first job runs");
				})
				.thenExecute(() -> keeper[0] = (StockKeeperBlockEntity) ReloadBusTests.reload(helper, KEEPER))
				.thenWaitUntil(() -> check(helper, keeper[0].node().isActive(), "not back on the network"))
				.thenExecuteFor(140, () -> {
					keeper[0].runRules();
					check(helper, jobs(helper, keeper[0]) <= 1, "ordered again after a load");
				})
				.thenExecute(() -> {
					check(helper, stored(helper, keeper[0], COBBLE) == 64 - WANTED,
							"cobblestone left " + stored(helper, keeper[0], COBBLE));
					insert(helper, keeper[0], STONE, WANTED);
				})
				.thenIdle(20)
				.thenExecute(() -> insert(helper, keeper[0], GLASS, WANTED))
				.thenExecuteFor(40, () -> keeper[0].runRules())
				.thenExecute(() -> {
					check(helper, jobs(helper, keeper[0]) == 0, "a job is left");
					check(helper, stored(helper, keeper[0], GLASS) == WANTED,
							"glass " + stored(helper, keeper[0], GLASS));
				})
				.thenSucceed();
	}

	/** Every switch, number and card of a rule comes back: a lost one could delete or craft the wrong amount. */
	static void keeperSettingsComeBack(GameTestHelper helper) {
		helper.setBlock(KEEPER, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(KEEPER));
		AEFluidKey water = AEFluidKey.of(Fluids.WATER);
		RuleOptions deletes = new RuleOptions(true, false, 777, true);
		RuleOptions crafts = new RuleOptions(false, true, 0, false);
		keeper.setRuleKey(2, COBBLE);
		keeper.setRuleTarget(2, 333);
		keeper.setRuleOptions(2, deletes);
		keeper.setRuleKey(8, water);
		keeper.setRuleTarget(8, 0);
		keeper.setRuleOptions(8, crafts);
		keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack(3));
		var loaded = (StockKeeperBlockEntity) ReloadBusTests.reload(helper, KEEPER);
		var rules = loaded.rules();
		check(helper, COBBLE.equals(rules.key(2)) && rules.target(2) == 333 && rules.options(2).equals(deletes),
				"row 2: " + rules.key(2) + " " + rules.target(2) + " " + rules.options(2));
		check(helper, water.equals(rules.key(8)) && rules.target(8) == 0 && rules.options(8).equals(crafts),
				"row 8: " + rules.key(8) + " " + rules.target(8) + " " + rules.options(8));
		check(helper, loaded.getUpgrades().getInstalledUpgrades(AEItems.SPEED_CARD) == 3, "the cards are gone");
		helper.succeed();
	}

	/** What a keeper unpacked and could not deliver yet is saved with it, and arrives once. */
	static void keeperOutgoingItemsComeBack(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		var level = helper.getLevel();
		var registries = level.registryAccess();
		StockKeeperBlockEntity[] loaded = new StockKeeperBlockEntity[1];
		CompoundTag saved = keeper.saveWithFullMetadata(registries);
		saved.put("outbox", StoredContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
				new StoredContents(List.of(new StoredContents.Entry(STONE, 5)))).getOrThrow());
		level.removeBlockEntity(keeper.getBlockPos());
		level.setBlockEntity(BlockEntity.loadStatic(keeper.getBlockPos(), keeper.getBlockState(), saved, registries));
		loaded[0] = (StockKeeperBlockEntity) ReloadBusTests.reload(helper, KEEPER);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenWaitUntil(() -> check(helper, stored(helper, loaded[0], STONE) == 5,
						"stone " + stored(helper, loaded[0], STONE)))
				.thenIdle(40)
				.thenExecute(() -> check(helper, stored(helper, loaded[0], STONE) == 5,
						"delivered again: " + stored(helper, loaded[0], STONE)))
				.thenSucceed();
	}

	/**
	 * Each network block still belongs to who placed it. A Security Station lets blocks that nobody
	 * placed stay, so a stranger's block that forgot its owner would be let in.
	 */
	static void blocksKeepTheirOwner(GameTestHelper helper) {
		ServerPlayer placer = SecurityNetwork.player(helper, "Placer");
		List<Block> blocks = List.of(StockContent.block.get(), CraftingQueueContent.block.get(),
				SecurityContent.block.get(), HoloContent.block.get(), PylonContent.block.get());
		var level = helper.getLevel();
		for (int i = 0; i < blocks.size(); i++) {
			BlockPos pos = new BlockPos(2 * i, 1, 1);
			helper.setBlock(pos, blocks.get(i));
			blocks.get(i).setPlacedBy(level, helper.absolutePos(pos), helper.getBlockState(pos), placer,
					new ItemStack(blocks.get(i)));
		}
		// A fake player counts as a machine, whose stations have no owner.
		SecurityStationBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(4, 1, 1))).placedBy(placer);
		helper.startSequence()
				.thenIdle(5)
				.thenExecute(() -> {
					checkOwners(helper, blocks, placer, "before the load");
					for (int i = 0; i < blocks.size(); i++) {
						ReloadBusTests.reload(helper, new BlockPos(2 * i, 1, 1));
					}
				})
				.thenIdle(5)
				.thenExecute(() -> checkOwners(helper, blocks, placer, "after the load"))
				.thenSucceed();
	}

	private static void checkOwners(GameTestHelper helper, List<Block> blocks, ServerPlayer placer, String when) {
		for (int i = 0; i < blocks.size(); i++) {
			var host = (IInWorldGridNodeHost) helper.getLevel().getBlockEntity(
					helper.absolutePos(new BlockPos(2 * i, 1, 1)));
			var node = host.getGridNode(Direction.UP);
			check(helper, node != null && placer.getUUID().equals(node.getOwningPlayerProfileId()),
					blocks.get(i) + " has no owner " + when);
		}
	}

	/** Two stations on a network: the one placed first guards it, also after both were loaded again. */
	static void firstStationStillGuards(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		BlockPos second = SecurityNetwork.CABLE.above();
		SecurityNetwork.station(helper, SecurityNetwork.STATION, SecurityNetwork.player(helper, "First"));
		SecurityNetwork.station(helper, second, SecurityNetwork.player(helper, "Second"));
		// The keys sort the other way round, so only the saved time can tell which came first.
		placedAt(helper, SecurityNetwork.STATION, 1000, new UUID(9, 9));
		placedAt(helper, second, 2000, new UUID(1, 1));
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					checkGuards(helper, second, "before the load");
					ReloadBusTests.reload(helper, second);
					ReloadBusTests.reload(helper, SecurityNetwork.STATION);
				})
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> checkGuards(helper, second, "after the load"))
				.thenSucceed();
	}

	private static void placedAt(GameTestHelper helper, BlockPos relative, long time, UUID key) {
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos pos = helper.absolutePos(relative);
		CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata(registries);
		saved.putLong("placed", time);
		saved.putUUID("key", key);
		level.removeBlockEntity(pos);
		level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries));
	}

	private static void checkGuards(GameTestHelper helper, BlockPos second, String when) {
		var first = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(SecurityNetwork.STATION)).status();
		var other = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(second)).status();
		check(helper, first == SecurityStationBlockEntity.Status.GUARDING
				&& other == SecurityStationBlockEntity.Status.STANDBY, when + ": " + first + ", " + other);
	}

	private static long jobs(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		return grid(helper, keeper).getCraftingService().getCpus().stream().filter(ICraftingCPU::isBusy).count();
	}

	private static void insert(GameTestHelper helper, StockKeeperBlockEntity keeper, AEItemKey key, long amount) {
		grid(helper, keeper).getStorageService().getInventory().insert(key, amount, Actionable.MODULATE,
				IActionSource.ofMachine(keeper));
	}

	private HardeningRound35Tests() {
	}
}
