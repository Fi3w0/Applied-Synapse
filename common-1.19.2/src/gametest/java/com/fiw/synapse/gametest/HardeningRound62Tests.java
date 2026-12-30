package com.fiw.synapse.gametest;

import net.minecraft.world.phys.Vec3;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.ring.AimPayload.Kind;
import com.fiw.synapse.ring.AimReader;
import com.fiw.synapse.scanner.BusChecks;
import com.fiw.synapse.scanner.ProblemCollector;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.parts.AEBasePart;

/** Hardening round 62: what grows with the number of import buses and planes on a network. */
final class HardeningRound62Tests {
	private static final BlockPos CONTROLLER = new BlockPos(4, 3, 4);
	/** Two cables on each of five sides of the controller, with four parts on each: all the channels there are. */
	private static final int PARTS = 40;
	private static final int BOOT_TICKS = 60;
	private static final int LOOKS = 20;
	/** Reports a bus on the first look. */
	private static final ScannerSettings AT_ONCE = new ScannerSettings(ScannerSettings.DEFAULT_SCAN_TICKS,
			ScannerSettings.DEFAULT_RANGE, ScannerSettings.DEFAULT_MAX_OUTLINES, 0,
			ScannerSettings.DEFAULT_ENERGY_PER_SCAN, ScannerSettings.DEFAULT_CAPACITY,
			ScannerSettings.DEFAULT_MEMORY_LIMIT, true);

	/**
	 * A look at a stuck import bus tries every slot in front of it. One scan does that for some of the buses,
	 * still tells about all of them, and gets round to each soon after the network has room again.
	 */
	static void scanLooksAtSomeBuses(GameTestHelper helper) {
		List<AEBasePart> buses = new ArrayList<>();
		star(helper, (cable, side) -> {
			helper.setBlock(cable.relative(side), Blocks.CHEST);
			BaseContainerBlockEntity.class.cast(TestCompat.at(helper, cable.relative(side)))
					.setItem(0, new ItemStack(Items.COBBLESTONE));
			buses.add(PartHelper.setPart(helper.getLevel(), helper.absolutePos(cable), side, null,
					AEParts.IMPORT_BUS.asItem()));
		});
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, buses.stream().allMatch(bus -> bus.getMainNode().isActive()), "not all buses are online");
					check(helper, looks(helper, buses, PARTS) == PARTS, "the first scan did not look at every bus");
				})
				.thenIdle(1)
				.thenExecute(() -> {
					long looks = looks(helper, buses, PARTS);
					check(helper, looks == BusChecks.LOOKS, "one scan looked at " + looks + " of " + PARTS + " buses");
				})
				.thenIdle(1)
				.thenExecute(() -> {
					grid(buses).getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(new Room()));
					looks(helper, buses, PARTS - BusChecks.LOOKS);
				})
				.thenIdle(1)
				.thenExecute(() -> looks(helper, buses, 0))
				.thenSucceed();
	}

	/** Runs a scan that has to report so many stuck buses, and returns how many it looked at. */
	private static long looks(GameTestHelper helper, List<AEBasePart> buses, int stuck) {
		long before = BusChecks.partitionBuildCount();
		GridLink link = new GridLink(helper.getLevel().dimension(), helper.absolutePos(CONTROLLER));
		var problems = ProblemCollector.scan(helper.getLevel().getServer(), link, grid(buses), AT_ONCE).problems();
		// The buses of one cable are one problem.
		long cables = problems.stream().filter(problem -> problem.box().kind() == ProblemKind.BUS_STUCK).count();
		check(helper, cables <= stuck && cables >= (stuck + 3) / 4, cables + " cables with stuck buses for " + stuck
				+ " stuck buses");
		return BusChecks.partitionBuildCount() - before;
	}

	/** The ring asks every plane about the block in the crosshair, so one that is far from it must cost next to nothing. */
	static void aimPassesFarPlanes(GameTestHelper helper) {
		List<AEBasePart> planes = new ArrayList<>();
		star(helper, (cable, side) -> {
			HarvestPlanePart plane = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cable), side, null,
					FarmingContent.plane.get());
			plane.getUpgrades().addItems(new ItemStack(FarmingContent.cropHarvesterModule.get()));
			planes.add(plane);
		});
		BlockPos stone = new BlockPos(12, 3, 12);
		helper.setBlock(stone, Blocks.STONE);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, planes.stream().allMatch(plane -> plane.getMainNode().isActive()),
							"not all planes are online");
					RingAimTests.expect(helper, stone, grid(planes), Kind.NOTHING);
					long each = (aimBytes(helper, stone, grid(planes)) - aimBytes(helper, stone, null)) / (PARTS * LOOKS);
					check(helper, each < 16, "a look past a far plane allocates " + each + " bytes");
				})
				.thenSucceed();
	}

	private static long aimBytes(GameTestHelper helper, BlockPos relative, @Nullable IGrid grid) {
		var player = TestCompat.player(helper, GameType.SURVIVAL);
		BlockPos pos = helper.absolutePos(relative);
		player.setPos(pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.3);
		player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos));
		player.setYHeadRot(player.getYRot());
		return PerfMeter.bytes(() -> {
			for (int i = 0; i < LOOKS; i++) {
				AimReader.read(player, grid);
			}
		});
	}

	private static void star(GameTestHelper helper, BiConsumer<BlockPos, Direction> part) {
		helper.setBlock(CONTROLLER, AEBlocks.CONTROLLER.block());
		helper.setBlock(CONTROLLER.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		for (Direction arm : Direction.values()) {
			for (int step = 1; step <= 2 && arm != Direction.DOWN; step++) {
				BlockPos cable = CONTROLLER.relative(arm, step);
				PartHelper.setPart(helper.getLevel(), helper.absolutePos(cable), null, null,
						AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
				for (Direction side : Direction.values()) {
					if (side.getAxis() != arm.getAxis()) {
						part.accept(cable, side);
					}
				}
			}
		}
	}

	private static IGrid grid(List<AEBasePart> parts) {
		return parts.get(0).getMainNode().getGrid();
	}

	/** Storage that takes everything. */
	private static final class Room implements MEStorage {
		private final KeyCounter held = new KeyCounter();

		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (mode == Actionable.MODULATE) {
				held.add(what, amount);
			}
			return amount;
		}

		@Override
		public void getAvailableStacks(KeyCounter out) {
			out.addAll(held);
		}

		@Override
		public Component getDescription() {
			return Component.literal("room");
		}
	}

	private HardeningRound62Tests() {
	}
}
