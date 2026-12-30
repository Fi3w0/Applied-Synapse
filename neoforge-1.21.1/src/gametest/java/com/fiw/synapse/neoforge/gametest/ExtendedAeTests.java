package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.EnumSet;
import java.util.List;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.terminal.EmitterCollector;
import com.fiw.synapse.terminal.EmitterEntry;
import com.glodblock.github.extendedae.common.EAESingletons;
import com.glodblock.github.extendedae.common.items.ItemMEPackingTape;
import com.glodblock.github.extendedae.common.parts.PartThresholdLevelEmitter;
import com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixPattern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEParts;
import appeng.parts.misc.InterfacePart;

/** Tests next to ExtendedAE. */
final class ExtendedAeTests {
	/** Its Threshold Level Emitter is listed with both bounds, and both can be changed. */
	@SuppressWarnings("unchecked")
	static void thresholdEmitterInTheTerminal(GameTestHelper helper) {
		var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("extendedae:threshold_level_emitter"));
		PartThresholdLevelEmitter emitter = AutomationNetwork.build(helper,
				(IPartItem<PartThresholdLevelEmitter>) item);
		AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
		emitter.getConfig().setStack(0, new GenericStack(iron, 1));
		emitter.setUpperValue(200);
		emitter.setLowerValue(100);
		PartTarget target = PartTarget.of(emitter);
		helper.startSequence()
				.thenIdle(AutomationNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					var grid = AutomationNetwork.grid(helper, emitter);
					List<EmitterEntry> rows = EmitterCollector.collect(grid);
					check(helper, rows.size() == 1, "expected the threshold emitter, got " + rows);
					EmitterEntry row = rows.getFirst();
					check(helper, row.kind().hasUpperBound() && iron.equals(row.watched()) && row.threshold() == 100
							&& row.upperThreshold() == 200, "wrong row " + row);
					check(helper, row.defaultName().equals(item.getDefaultInstance().getHoverName().getString()),
							"named " + row.defaultName());

					var chunk = helper.getLevel().getChunkAt(emitter.getBlockEntity().getBlockPos());
					chunk.setUnsaved(false);
					check(helper, EmitterCollector.setThreshold(grid, helper.getLevel().getServer(), target, 5, 50), "not changed");
					check(helper, chunk.isUnsaved(), "the new bounds are not written with the world");
					check(helper, emitter.getLowerValue() == 5 && emitter.getUpperValue() == 50, "wrong bounds");
					// Crossed bounds would switch this emitter off for good.
					EmitterCollector.setThreshold(grid, helper.getLevel().getServer(), target, 80, 60);
					check(helper, emitter.checkSanity() && emitter.getUpperValue() == 60, "the bounds are crossed");
					check(helper, EmitterCollector.bulkSetThreshold(grid, helper.getLevel().getServer(), List.of(target), 30) == 1,
							"bulk change missed it");
					check(helper, emitter.checkSanity() && emitter.getUpperValue() == 30, "bulk crossed the bounds");
				})
				.thenSucceed();
	}

	/** The Network Scanner reads the patterns in an Assembler Matrix too. */
	static void brokenPatternInTheAssemblerMatrix(GameTestHelper helper) {
		BlockPos cable = ScannerTests.buildRow(helper, 0);
		BlockPos matrix = new BlockPos(1, 1, 1);
		helper.setBlock(matrix, BuiltInRegistries.BLOCK.get(
				ResourceLocation.parse("extendedae:assembler_matrix_pattern")));
		var patterns = TileAssemblerMatrixPattern.class.cast(helper.getBlockEntity(matrix));
		patterns.getPatternInventory().setItemDirect(0, ScannerTests.stalePattern(helper));
		helper.startSequence()
				// A lone matrix block has no open side: open it instead of building the whole multiblock.
				.thenIdle(20)
				.thenExecute(() -> patterns.getMainNode().setExposedOnSides(EnumSet.allOf(Direction.class)))
				.thenIdle(AutomationNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					var problems = ScannerTests.scan(helper, ScannerTests.link(helper, cable), cable);
					check(helper, ScannerTests.count(problems, ProblemKind.BROKEN_PATTERN) == 1, "got " + problems);
				})
				.thenSucceed();
	}

	/**
	 * A part packed with ExtendedAE's tape is a part: a stranger cannot put it on a cable next to a
	 * guarded network, the owner can.
	 */
	static void packedPartNextToAGuardedNetwork(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		var owner = SecurityNetwork.player(helper, "Owner");
		var stranger = SecurityNetwork.player(helper, "Stranger");
		SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		BlockPos cable = SecurityNetwork.CABLE.south();
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> SecurityNetwork.cable(helper, cable, stranger))
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					usePacked(helper, stranger, cable);
					check(helper, partOn(helper, cable) == null, "a stranger placed a packed part");
					usePacked(helper, owner, cable);
					check(helper, partOn(helper, cable) instanceof InterfacePart, "the owner could not place it");
				})
				.thenSucceed();
	}

	/** Strangers use a Community Terminal, but not with a tool of an add-on in hand. */
	static void addonToolOnAPublicTerminal(GameTestHelper helper) {
		SecurityNetwork.build(helper, (IPartItem<?>) CommunityContent.item.get());
		var owner = SecurityNetwork.player(helper, "Owner");
		var stranger = SecurityNetwork.player(helper, "Stranger");
		SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BlockPos pos = helper.absolutePos(SecurityNetwork.CABLE);
					Vec3 terminal = pos.getCenter().add(0, 0, -0.45);
					ItemStack tape = new ItemStack(BuiltInRegistries.ITEM.get(
							ResourceLocation.parse("extendedae:me_packing_tape")));
					check(helper, !tape.isEmpty(), "no packing tape");
					check(helper, GuardRules.mayUse(stranger, helper.getLevel(), pos, terminal, new ItemStack(Items.DIRT)),
							"a stranger cannot use the public terminal");
					check(helper, !GuardRules.mayUse(stranger, helper.getLevel(), pos, terminal, tape),
							"a stranger may use the tape on it");
					check(helper, GuardRules.mayUse(owner, helper.getLevel(), pos, terminal, tape), "the owner may not");
				})
				.thenSucceed();
	}

	/** Clicks the south side of the cable's middle with a packed ME Interface. */
	private static void usePacked(GameTestHelper helper, ServerPlayer player, BlockPos cable) {
		ItemStack pack = new ItemStack(EAESingletons.PACKAGE);
		pack.set(EAESingletons.IS_PART, true);
		pack.set(EAESingletons.TAPE_PART_DATA, new ItemMEPackingTape.PartPackageData(
				BuiltInRegistries.ITEM.getKey(AEParts.INTERFACE.asItem()), new CompoundTag()));
		BlockPos pos = helper.absolutePos(cable);
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, pack);
		player.gameMode.useItemOn(player, helper.getLevel(), pack, InteractionHand.MAIN_HAND,
				new BlockHitResult(pos.getCenter().add(0, 0, 0.12), Direction.SOUTH, pos, false));
	}

	private static IPart partOn(GameTestHelper helper, BlockPos cable) {
		return PartHelper.getPart(helper.getLevel(), helper.absolutePos(cable), Direction.SOUTH);
	}

	private ExtendedAeTests() {
	}
}
