package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.Collection;
import java.util.concurrent.Future;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;

/** Work and waits that were under way at a save, loaded while things around them changed or are missing. */
final class ReloadJobsTests {
	private static final AEItemKey INGOT = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey BLOCK = AEItemKey.of(Items.IRON_BLOCK);
	private static final BlockPos DRIVE = new BlockPos(1, 1, 1);
	private static final BlockPos CPU = new BlockPos(3, 1, 1);

	/**
	 * Saved while its alarm is on, and the stuck job is gone before the alarm would go off again:
	 * the lamp behind the block it powers, saved lit, must go dark. AE2 itself only tells the blocks
	 * that touch the cable.
	 */
	static void watchdogSignalEnds(GameTestHelper helper) {
		CraftingWatchdogPart watchdog = WatchdogTests.build(helper);
		CraftingWatchdogPart[] loaded = new CraftingWatchdogPart[1];
		BlockPos lamp = AutomationNetwork.DUST.north();
		helper.setBlock(AutomationNetwork.DUST, Blocks.STONE);
		helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
		WatchdogTests.startJob(helper, watchdog, () -> watchdog.setSeconds(5))
				.thenWaitUntil(() -> check(helper, lit(helper, lamp), "the alarm is not on"))
				.thenExecute(() -> {
					AutomationNetwork.grid(helper, watchdog).getCraftingService().getCpus()
							.forEach(ICraftingCPU::cancelJob);
					loaded[0] = (CraftingWatchdogPart) ((IPartHost) ReloadBusTests.reload(helper,
							AutomationNetwork.CABLE)).getPart(Direction.NORTH);
				})
				.thenIdle(AutomationNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, loaded[0].seconds() == 5 && loaded[0].getMainNode().isActive(), "not loaded");
					check(helper, !loaded[0].isStuck(), "the alarm is on without a job");
					check(helper, !lit(helper, lamp), "the lamp is still lit");
				})
				.thenSucceed();
	}

	private static boolean lit(GameTestHelper helper, BlockPos lamp) {
		return helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT);
	}

	/**
	 * Saved in the middle of a craft and loaded before the drive with the loose ingots, as when the
	 * drive's chunk comes later. With 81 loose and 64 wanted the keeper must not unpack its block.
	 */
	static void keeperWaitsForItsDrives(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockCraftTests.slowKeeper(helper);
		StockKeeperBlockEntity[] loaded = new StockKeeperBlockEntity[1];
		CompoundTag[] drive = new CompoundTag[1];
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos drivePos = helper.absolutePos(DRIVE);
		// The keeper reaches the power without the drive between them.
		helper.setBlock(StockKeeperTests.KEEPER.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					StockCraftTests.start(helper, keeper);
					keeper.setRuleOptions(0, RuleOptions.NONE.withRefill(true));
				})
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, keeper.crafterBusy(), "not crafting");
					drive[0] = level.getBlockEntity(drivePos).saveWithFullMetadata(registries);
					level.removeBlockEntity(drivePos);
					loaded[0] = (StockKeeperBlockEntity) ReloadBusTests.reload(helper, StockKeeperTests.KEEPER);
				})
				.thenWaitUntil(() -> check(helper, loaded[0].store().count(BLOCK) == 1, "the craft did not finish"))
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, !loaded[0].crafterBusy() && loaded[0].store().count(BLOCK) == 1,
							"unpacked its block while the drive was not loaded");
					level.setBlockEntity(BlockEntity.loadStatic(drivePos, level.getBlockState(drivePos), drive[0],
							registries));
				})
				.thenIdle(160)
				.thenExecute(() -> {
					long loose = StockKeeperTests.stored(helper, loaded[0], INGOT);
					long blocks = StockKeeperTests.stored(helper, loaded[0], BLOCK);
					check(helper, loose == 81 && blocks == 1, "loose " + loose + ", blocks " + blocks);
					// The rules do run again: with less loose than wanted it unpacks.
					StockKeeperTests.grid(helper, loaded[0]).getStorageService().getInventory().extract(INGOT, 40,
							Actionable.MODULATE, IActionSource.empty());
				})
				.thenWaitUntil(() -> check(helper, StockKeeperTests.stored(helper, loaded[0], INGOT) == 50,
						"the rules never ran again"))
				.thenSucceed();
	}

	/**
	 * A CPU asked the keeper to unpack a block, and after a load the CPU's chunk comes later than the
	 * keeper's. The ingots must wait for it: a CPU that finds them already in the network waits for ever.
	 */
	static void keeperWaitsForTheCpu(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockCraftTests.slowKeeper(helper);
		StockKeeperBlockEntity[] loaded = new StockKeeperBlockEntity[1];
		Future<?>[] planning = new Future<?>[1];
		CompoundTag[] cpu = new CompoundTag[1];
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos cpuPos = helper.absolutePos(CPU);
		IActionSource source = IActionSource.ofMachine(keeper);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					var grid = StockKeeperTests.grid(helper, keeper);
					grid.getStorageService().getInventory().insert(BLOCK, 1, Actionable.MODULATE, source);
					keeper.setRuleItem(0, INGOT);
					planning[0] = grid.getCraftingService().beginCraftingCalculation(level, () -> source, INGOT, 9,
							CalculationStrategy.REPORT_MISSING_ITEMS);
				})
				.thenWaitUntil(() -> check(helper, planning[0].isDone(), "still planning"))
				.thenExecute(() -> check(helper, StockKeeperTests.grid(helper, keeper).getCraftingService()
						.submitJob((ICraftingPlan) planning[0].resultNow(), null, null, false, source).successful(),
						"job refused"))
				.thenWaitUntil(() -> check(helper, keeper.crafterBusy(), "the keeper was not asked to unpack"))
				.thenExecute(() -> {
					cpu[0] = level.getBlockEntity(cpuPos).saveWithFullMetadata(registries);
					level.removeBlockEntity(cpuPos);
					loaded[0] = (StockKeeperBlockEntity) ReloadBusTests.reload(helper, StockKeeperTests.KEEPER);
				})
				.thenIdle(5)
				.thenWaitUntil(() -> check(helper, loaded[0].node().isActive() && !loaded[0].crafterBusy(),
						"the unpacking did not finish"))
				.thenIdle(5)
				.thenExecute(() -> level.setBlockEntity(
						BlockEntity.loadStatic(cpuPos, level.getBlockState(cpuPos), cpu[0], registries)))
				.thenIdle(20)
				.thenExecute(() -> check(helper, cpus(helper, loaded[0]).size() == 1, "the CPU did not load"))
				.thenWaitUntil(() -> {
					long loose = StockKeeperTests.stored(helper, loaded[0], INGOT);
					check(helper, loose == 9 && cpus(helper, loaded[0]).stream().noneMatch(ICraftingCPU::isBusy),
							"the job never ended, loose " + loose);
				})
				.thenSucceed();
	}

	private static Collection<ICraftingCPU> cpus(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		return StockKeeperTests.grid(helper, keeper).getCraftingService().getCpus();
	}

	/** Logging out and in again is no way around the Totem backup's cooldown. The ring comes back too. */
	static void totemCooldownSurvivesRelog(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.TOTEM_OF_UNDYING, 3);
			Player before = rig.wearer(rig.ring(RingRig.card(RingCard.TOTEM_BACKUP)));
			popTotem(before);
			check(helper, before.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "no totem in the offhand");
			before.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

			var registries = helper.getLevel().registryAccess();
			var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
			before.saveWithoutId(out);
			RingService.forget(before);
			Player after = helper.makeMockPlayer(GameType.SURVIVAL);
			after.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, out.buildResult()));
			check(helper, ItemStack.isSameItemSameComponents(RingContent.slot.get(after), RingContent.slot.get(before)),
					"the ring changed: " + RingContent.slot.get(after));
			popTotem(after);
			check(helper, after.getOffhandItem().isEmpty() && rig.stored(Items.TOTEM_OF_UNDYING) == 2,
					"a second totem right after logging in");
			RingService.forget(after);
		}).thenSucceed();
	}

	private static void popTotem(Player player) {
		RingService.totemUsed(player, InteractionHand.OFF_HAND);
		RingService.tick(player);
	}

	/**
	 * A plane loads with a tree half felled, and one log of it stands in a chunk that is not loaded
	 * yet. That log stays on the list, and falls once its chunk is there.
	 */
	static void treeWaitsForItsChunk(GameTestHelper helper) {
		BlockPos cable = new BlockPos(1, 2, 2);
		FarmingTestRig rig = new FarmingTestRig(helper, cable, Direction.EAST, true);
		HarvestPlanePart[] plane = new HarvestPlanePart[1];
		var level = helper.getLevel();
		BlockPos near = helper.absolutePos(new BlockPos(2, 2, 2));
		int[] chunk = { (near.getX() >> 4) + 3000, near.getZ() >> 4 };
		while (level.getChunkSource().hasChunk(chunk[0], chunk[1])) {
			chunk[0] += 8;
		}
		BlockPos far = new BlockPos((chunk[0] << 4) + 8, near.getY(), (chunk[1] << 4) + 8);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					level.setBlock(near, Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
					plane[0] = reloadWithTree(helper, cable, near, far);
				})
				.thenWaitUntil(() -> check(helper, level.getBlockState(near).isAir(), "the near log still stands"))
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, !level.getChunkSource().hasChunk(chunk[0], chunk[1]), "the plane loaded the chunk");
					level.setChunkForced(chunk[0], chunk[1], true);
					level.getChunk(chunk[0], chunk[1]);
					level.setBlock(far, Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
				})
				.thenIdle(80)
				.thenExecute(() -> {
					boolean felled = level.getBlockState(far).isAir();
					level.setBlock(far, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					level.setChunkForced(chunk[0], chunk[1], false);
					check(helper, felled, "the log in the late chunk was forgotten");
					long logs = plane[0].getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG));
					check(helper, logs == 2, "logs stored: " + logs);
				})
				.thenSucceed();
	}

	/** Loads the cable block again, its plane with these logs left of an oak. */
	private static HarvestPlanePart reloadWithTree(GameTestHelper helper, BlockPos cable, BlockPos... logs) {
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos pos = helper.absolutePos(cable);
		CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata(registries);
		ListTag tree = new ListTag();
		for (BlockPos log : logs) {
			tree.add(BlockPos.CODEC.encodeStart(NbtOps.INSTANCE, log).getOrThrow());
		}
		CompoundTag part = saved.getCompoundOrEmpty(Direction.EAST.getSerializedName());
		check(helper, part.contains("tree"), "no plane in " + saved.keySet());
		part.put("tree", tree);
		part.putString("tree_log", "minecraft:oak_log");
		level.removeBlockEntity(pos);
		BlockEntity loaded = BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries);
		level.setBlockEntity(loaded);
		return (HarvestPlanePart) ((IPartHost) loaded).getPart(Direction.EAST);
	}

	private ReloadJobsTests() {
	}
}
