package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.dust;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.grid;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.insert;

import java.util.List;
import java.util.concurrent.Future;

import com.fiw.synapse.crafting.CraftingWatchdogMenu;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.WatchdogReport;
import com.fiw.synapse.crafting.cpu.CraftingCpus;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.core.network.serverbound.GuiActionPacket;
import appeng.core.network.serverbound.InventoryActionPacket;
import appeng.helpers.InventoryAction;

/** Edge-case game tests for the ME Crafting Watchdog. */
final class WatchdogEdgeTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey SAND = AEItemKey.of(Items.SAND);
	private static final AEItemKey GLASS = AEItemKey.of(Items.GLASS);
	private static final BlockPos CELL = new BlockPos(0, 1, 1);
	private static final BlockPos CPU_ONE = CABLE.east();
	private static final BlockPos CPU_TWO = new BlockPos(0, 1, 2);

	/** Unpowered placement, power loss while stuck, recovery, and forged packets. */
	static void offlineAndForgedPackets(GameTestHelper helper) {
		BlockPos loneCable = new BlockPos(2, 1, 4);
		var level = helper.getLevel();
		PartHelper.setPart(level, helper.absolutePos(loneCable), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		@SuppressWarnings("unchecked")
		CraftingWatchdogPart unpowered = PartHelper.setPart(level, helper.absolutePos(loneCable), Direction.NORTH,
				null, (IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		check(helper, unpowered != null, "unpowered watchdog not placed");

		CraftingWatchdogPart watchdog = buildRig(helper, false);
		Future<?>[] planFuture = new Future<?>[1];
		IActionSource source = IActionSource.ofMachine(watchdog);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					unpowered.setSeconds(1);
					check(helper, !unpowered.isStuck() && unpowered.report().equals(WatchdogReport.IDLE),
							"unpowered watchdog not idle");

					watchdog.setSeconds(2);
					insert(helper, watchdog, COBBLE, 10);
					planFuture[0] = plan(helper, watchdog, source, STONE);
				})
				.thenWaitUntil(() -> check(helper, planFuture[0].isDone(), "planning stone"))
				.thenExecute(() -> submit(helper, watchdog, planFuture[0], source))
				.thenWaitUntil(() -> check(helper, dust(helper) == 15 && watchdog.isStuck(),
						"watchdog did not fire: dust=" + dust(helper)))
				.thenExecute(() -> {
					// Cut power: watchdog must drop signal and clear report.
					helper.setBlock(CELL, Blocks.AIR);
				})
				.thenWaitUntil(() -> check(helper, !watchdog.isStuck() && dust(helper) == 0
						&& watchdog.report().equals(WatchdogReport.IDLE),
						"power loss left watchdog stuck=" + watchdog.isStuck() + " dust=" + dust(helper)))
				.thenExecute(() -> {
					// Restore power: watchdog must detect the stuck job again.
					helper.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
				})
				.thenWaitUntil(() -> check(helper, watchdog.isStuck() && dust(helper) == 15,
						"watchdog did not recover after power restored"))
				.thenExecute(() -> {
					// Forged packet checks.
					BlockPos pos = watchdog.getBlockEntity().getBlockPos();
					EmitterEdgeTests.TestServerPlayer intruder = EmitterEdgeTests.positionedPlayer(helper, pos);
					sendIntAction(helper, intruder, intruder.containerMenu.containerId, "setSeconds", 99);
					check(helper, watchdog.seconds() == 2, "intruder without menu mutated watchdog");

					EmitterEdgeTests.TestServerPlayer player = EmitterEdgeTests.positionedPlayer(helper, pos);
					CraftingWatchdogMenu menu = openWatchdogMenu(player, 1, watchdog);
					int cid = menu.containerId;

					// Negative & huge values must clamp BOTH host and menu.
					sendIntAction(helper, player, cid, "setSeconds", -50);
					check(helper, watchdog.seconds() == 1 && menu.seconds() == 1,
							"negative seconds: host=" + watchdog.seconds() + " menu=" + menu.seconds());
					sendIntAction(helper, player, cid, "setSeconds", 999_999);
					check(helper, watchdog.seconds() == 3600 && menu.seconds() == 3600,
							"huge seconds: host=" + watchdog.seconds() + " menu=" + menu.seconds());
					sendIntAction(helper, player, cid, "setSeconds", 20);
					check(helper, watchdog.seconds() == 20, "valid setSeconds failed");

					// Wrong containerId -> rejected.
					sendIntAction(helper, player, cid + 50, "setSeconds", 77);
					check(helper, watchdog.seconds() == 20, "wrong containerId mutated watchdog");

					// Out of reach (50 blocks away) -> rejected for both GuiActionPacket and SET_FILTER.
					player.setPos(pos.getX() + 50.5, pos.getY(), pos.getZ() + 0.5);
					check(helper, !menu.stillValid(player), "watchdog menu stayed valid 50 blocks away");
					sendIntAction(helper, player, cid, "setSeconds", 88);
					check(helper, watchdog.seconds() == 20,
							"out-of-reach forged packet mutated watchdog to " + watchdog.seconds());
					new InventoryActionPacket(InventoryAction.SET_FILTER, 0, new ItemStack(Items.DIAMOND))
							.handleOnServer(player);
					check(helper, watchdog.filter() == null,
							"out-of-reach SET_FILTER mutated watchdog filter");

					// Spectator -> rejected.
					player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
					player.spectator = true;
					check(helper, !watchdog.onUseWithoutItem(player, Vec3.ZERO),
							"spectator was allowed to use watchdog");
					check(helper, !menu.stillValid(player), "watchdog menu stayed valid for spectator");
					sendIntAction(helper, player, cid, "setSeconds", 99);
					check(helper, watchdog.seconds() == 20,
							"spectator forged packet mutated watchdog to " + watchdog.seconds());
					new InventoryActionPacket(InventoryAction.SET_FILTER, 0, new ItemStack(Items.DIAMOND))
							.handleOnServer(player);
					check(helper, watchdog.filter() == null,
							"spectator SET_FILTER mutated watchdog filter");

					// Removed part -> rejected immediately.
					player.spectator = false;
					CraftingWatchdogMenu openMenu = openWatchdogMenu(player, 2, watchdog);
					watchdog.getHost().removePart(watchdog);
					check(helper, !openMenu.stillValid(player),
							"watchdog menu stayed valid after part removal");
					sendIntAction(helper, player, openMenu.containerId, "setSeconds", 123);
					check(helper, watchdog.seconds() == 20,
							"forged packet mutated removed watchdog to " + watchdog.seconds());
					new InventoryActionPacket(InventoryAction.SET_FILTER, 0, new ItemStack(Items.DIAMOND))
							.handleOnServer(player);
					check(helper, watchdog.filter() == null,
							"SET_FILTER mutated removed watchdog filter");
				})
				.thenSucceed();
	}

	private static CraftingWatchdogMenu openWatchdogMenu(ServerPlayer player, int id,
			CraftingWatchdogPart watchdog) {
		var menu = new CraftingWatchdogMenu(WatchdogContent.menu.get(), id, player.getInventory(), watchdog);
		player.containerMenu = menu;
		return menu;
	}

	/** Several concurrent jobs, cancelling the oldest, and replacing a job on the same CPU mid-poll. */
	static void severalAndCancelledJobs(GameTestHelper helper) {
		CraftingWatchdogPart watchdog = buildRig(helper, true);
		IActionSource source = IActionSource.ofMachine(watchdog);
		Future<?>[] stonePlan = new Future<?>[1];
		Future<?>[] glassPlan = new Future<?>[1];
		Future<?>[] replacementPlan = new Future<?>[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					watchdog.setSeconds(3);
					insert(helper, watchdog, COBBLE, 20);
					insert(helper, watchdog, SAND, 20);
					stonePlan[0] = plan(helper, watchdog, source, STONE);
				})
				.thenWaitUntil(() -> check(helper, stonePlan[0].isDone(), "planning stone"))
				.thenExecute(() -> submit(helper, watchdog, stonePlan[0], source))
				.thenIdle(40)
				.thenExecute(() -> {
					glassPlan[0] = plan(helper, watchdog, source, GLASS);
				})
				.thenWaitUntil(() -> check(helper, glassPlan[0].isDone(), "planning glass"))
				.thenExecute(() -> submit(helper, watchdog, glassPlan[0], source))
				.thenWaitUntil(() -> check(helper, watchdog.isStuck() && dust(helper) == 15,
						"stone job did not fire watchdog"))
				.thenExecute(() -> {
					var rep = watchdog.report();
					check(helper, rep.running() == 2, "expected 2 running jobs, got " + rep.running());
					check(helper, rep.job() != null && STONE.equals(rep.job().what()),
							"expected longest job to be stone, got " + rep.job());
					// Cancel ONLY the stone job while glass is still below threshold.
					for (ICraftingCPU cpu : grid(helper, watchdog).getCraftingService().getCpus()) {
						var status = cpu.getJobStatus();
						if (status != null && STONE.equals(status.crafting().what())) {
							cpu.cancelJob();
						}
					}
				})
				.thenWaitUntil(() -> check(helper, !watchdog.isStuck() && dust(helper) == 0
						&& watchdog.report().running() == 1,
						"cancelling oldest job did not clear alarm: stuck=" + watchdog.isStuck()
								+ " running=" + watchdog.report().running()))
				.thenWaitUntil(() -> check(helper, watchdog.isStuck() && dust(helper) == 15
						&& watchdog.report().job() != null && GLASS.equals(watchdog.report().job().what()),
						"second job (glass) did not fire: " + watchdog.report()))
				.thenExecute(() -> {
					// Pre-calculate a brand-new Glass job so we can cancel + resubmit in the exact same tick!
					replacementPlan[0] = plan(helper, watchdog, source, GLASS);
				})
				.thenWaitUntil(() -> check(helper, replacementPlan[0].isDone(), "planning replacement glass"))
				.thenExecute(() -> {
					// Cancel the stuck Glass job and immediately submit a brand-new Glass job on the same CPU.
					ICraftingCPU busyCpu = grid(helper, watchdog).getCraftingService().getCpus().stream()
							.filter(ICraftingCPU::isBusy)
							.findFirst()
							.orElseThrow();
					Object oldId = CraftingCpus.jobId(busyCpu);
					busyCpu.cancelJob();
					var result = grid(helper, watchdog).getCraftingService()
							.submitJob((ICraftingPlan) replacementPlan[0].resultNow(), null, busyCpu, false, source);
					check(helper, result.successful(), "replacement job refused: " + result.errorCode());
					// Same output, count and progress: only the job id tells the two jobs apart.
					Object newId = CraftingCpus.jobId(busyCpu);
					check(helper, oldId != null && newId != null && !oldId.equals(newId),
							"replacement job has the same id as the old one: " + oldId + " / " + newId);
				})
				// After 1 poll (~25 ticks), the replacement job is fresh (< 3 s), so watchdog MUST reset!
				.thenIdle(25)
				.thenExecute(() -> {
					check(helper, !watchdog.isStuck() && dust(helper) == 0,
							"replaced job on same CPU did not reset stall timer: ticks="
									+ watchdog.report().ticks() + " stuck=" + watchdog.isStuck());
				})
				.thenWaitUntil(() -> check(helper, watchdog.isStuck() && dust(helper) == 15,
						"replacement job never fired after 3 s"))
				.thenSucceed();
	}

	/** Reloading the watchdog cable (with and without cancelled job) and reloading the crafting CPU. */
	static void reloadedJobs(GameTestHelper helper) {
		CraftingWatchdogPart[] watchdog = { buildRig(helper, false) };
		IActionSource source = IActionSource.ofMachine(watchdog[0]);
		Future<?>[] planFuture = new Future<?>[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					watchdog[0].setSeconds(2);
					watchdog[0].getConfig().addFilter(Items.STONE);
					insert(helper, watchdog[0], COBBLE, 10);
					planFuture[0] = plan(helper, watchdog[0], source, STONE);
				})
				.thenWaitUntil(() -> check(helper, planFuture[0].isDone(), "planning stone"))
				.thenExecute(() -> submit(helper, watchdog[0], planFuture[0], source))
				.thenWaitUntil(() -> check(helper, watchdog[0].isStuck() && dust(helper) == 15,
						"initial job did not fire"))
				.thenExecute(() -> {
					// 1. Reload the Crafting CPU block entity while the job is stuck.
					reloadBlockEntity(helper, CPU_ONE);
				})
				.thenIdle(BOOT_TICKS)
				.thenWaitUntil(() -> check(helper, watchdog[0].isStuck() && dust(helper) == 15
						&& watchdog[0].report().job() != null && STONE.equals(watchdog[0].report().job().what()),
						"watchdog did not track reloaded CPU job: " + watchdog[0].report()))
				.thenExecute(() -> {
					// 2. Reload the Watchdog's cable block entity while the job is still stuck.
					BlockEntity loaded = reloadBlockEntity(helper, CABLE);
					watchdog[0] = (CraftingWatchdogPart) ((IPartHost) loaded).getPart(Direction.NORTH);
					check(helper, watchdog[0].seconds() == 2 && STONE.equals(watchdog[0].filter()),
							"watchdog settings lost on reload: s=" + watchdog[0].seconds()
									+ " f=" + watchdog[0].filter());
				})
				.thenIdle(BOOT_TICKS)
				.thenWaitUntil(() -> check(helper, watchdog[0].isStuck() && dust(helper) == 15,
						"reloaded watchdog did not fire again"))
				.thenExecute(() -> {
					// 3. Cancel job AND reload cable immediately while dust was 15: dust MUST NOT stay stuck at 15!
					grid(helper, watchdog[0]).getCraftingService().getCpus().forEach(ICraftingCPU::cancelJob);
					BlockEntity loaded = reloadBlockEntity(helper, CABLE);
					watchdog[0] = (CraftingWatchdogPart) ((IPartHost) loaded).getPart(Direction.NORTH);
				})
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, !watchdog[0].isStuck() && dust(helper) == 0,
							"dust stayed stuck after reload with cancelled job: stuck="
									+ watchdog[0].isStuck() + " dust=" + dust(helper));
				})
				.thenSucceed();
	}

	@SuppressWarnings("unchecked")
	private static CraftingWatchdogPart buildRig(GameTestHelper helper, boolean twoCpus) {
		CraftingWatchdogPart watchdog = AutomationNetwork.build(helper,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		helper.setBlock(CPU_ONE, AEBlocks.CRAFTING_STORAGE_64K.block());
		if (twoCpus) {
			// Separated from CPU_ONE so AE2 forms two distinct 1-block CPU clusters.
			helper.setBlock(CPU_TWO, AEBlocks.CRAFTING_STORAGE_64K.block());
		}
		BlockPos provider = CABLE.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(provider.above(), Blocks.CHEST);
		var inv = helper.getBlockEntity(provider, PatternProviderBlockEntity.class).getLogic().getPatternInv();
		inv.addItems(PatternDetailsHelper.encodeProcessingPattern(
				List.of(new GenericStack(COBBLE, 1)), List.of(new GenericStack(STONE, 1))));
		if (twoCpus) {
			inv.addItems(PatternDetailsHelper.encodeProcessingPattern(
					List.of(new GenericStack(SAND, 1)), List.of(new GenericStack(GLASS, 1))));
		}
		return watchdog;
	}

	private static Future<ICraftingPlan> plan(GameTestHelper helper, CraftingWatchdogPart watchdog,
			IActionSource source, AEItemKey output) {
		return grid(helper, watchdog).getCraftingService().beginCraftingCalculation(
				helper.getLevel(), () -> source, output, 1, CalculationStrategy.REPORT_MISSING_ITEMS);
	}

	private static void submit(GameTestHelper helper, CraftingWatchdogPart watchdog, Future<?> planFuture,
			IActionSource source) {
		ICraftingPlan plan = (ICraftingPlan) planFuture.resultNow();
		check(helper, !plan.simulation(), "plan missing items: " + plan.missingItems());
		var result = grid(helper, watchdog).getCraftingService().submitJob(plan, null, null, false, source);
		check(helper, result.successful(), "job refused: " + result.errorCode());
	}

	private static BlockEntity reloadBlockEntity(GameTestHelper helper, BlockPos relativePos) {
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos abs = helper.absolutePos(relativePos);
		BlockEntity old = level.getBlockEntity(abs);
		CompoundTag saved = old.saveWithFullMetadata(registries);
		level.removeBlockEntity(abs);
		BlockEntity loaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, registries);
		check(helper, loaded != null, "failed to reload block entity at " + relativePos);
		level.setBlockEntity(loaded);
		return loaded;
	}

	private static void sendIntAction(GameTestHelper helper, ServerPlayer player, int containerId, String action,
			int value) {
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
		ByteBufCodecs.INT.encode(buf, value);
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		new GuiActionPacket(containerId, action, bytes).handleOnServer(player);
	}

	private WatchdogEdgeTests() {
	}
}
