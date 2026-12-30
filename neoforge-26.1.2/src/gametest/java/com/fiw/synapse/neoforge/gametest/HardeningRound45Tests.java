package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.QueuedCraft;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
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
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Hardening round 45: one value of a save that cannot be read costs that value, and nothing beside it. */
final class HardeningRound45Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final BlockPos POS = new BlockPos(1, 1, 1);
	/** Values that follow from the broken one, so they are right to change with it. */
	private static final List<String> MEANT = List.of(
			// A tree is felled from a place, without a tree there is none.
			"plane \\[tree\\]=.* cost tree_from",
			// AE2's own list: an item is two values, and empty places at the end are not saved.
			"terminal \\[public, \\d(, #t?)?\\]=.* cost (#t?|entry 1)",
			// Progress never passes the duration.
			"keeper \\[craft, duration\\]=.* cost progress",
			// Now both rules say row 0, and a row holds one.
			"keeper \\[rules, 1, row\\]=.* cost entry 0",
			// The next number stays above every job's.
			"queue \\[queue, \\d, id\\]=.* cost nextId",
			// The last message is one sentence. Without it nothing is left to show as an error.
			"queue \\[status.*\\]=.* cost (all of it|failed|translate|with|entry 0)");

	/** Cable parts with every setting used. */
	@SuppressWarnings("unchecked")
	static void partsOutliveABrokenValue(GameTestHelper helper) {
		List<String> faults = new ArrayList<>();
		AnalogLevelEmitterPart emitter = part(helper, Direction.UP,
				(IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
		emitter.getConfig().setStack(0, new GenericStack(IRON, 1));
		emitter.setBounds(3, 9);
		faults.addAll(lost(helper, "emitter", emitter, save(helper, emitter)));

		CraftingWatchdogPart watchdog = part(helper, Direction.DOWN,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		watchdog.getConfig().setStack(0, new GenericStack(IRON, 1));
		watchdog.setSeconds(77);
		faults.addAll(lost(helper, "watchdog", watchdog, save(helper, watchdog)));

		RuleImportBusPart bus = part(helper, Direction.NORTH, (IPartItem<RuleImportBusPart>) BusContent.importBus.get());
		bus.setPriority(4);
		bus.setBoundEnabled(true);
		bus.getUpgrades().addItems(AEItems.SPEED_CARD.stack());
		bus.holdBack(IRON, 5);
		bus.holdBack(GOLD, 6);
		faults.addAll(lost(helper, "bus", bus, save(helper, bus)));

		HarvestPlanePart plane = part(helper, Direction.EAST, (IPartItem<HarvestPlanePart>) FarmingContent.plane.get());
		faults.addAll(lost(helper, "plane", plane, felling(helper, plane)));

		CommunityTerminalPart terminal = part(helper, Direction.WEST,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		faults.addAll(lost(helper, "terminal", terminal, used(helper, terminal)));
		check(helper, faults.isEmpty(), faults.size() + ": " + String.join("\n", faults));
		helper.succeed();
	}

	/** The same for the blocks. */
	static void blocksOutliveABrokenValue(GameTestHelper helper) {
		List<String> faults = new ArrayList<>();
		var keeper = (StockKeeperBlockEntity) place(helper, StockContent.block.get());
		faults.addAll(lost(helper, "keeper", keeper, crafting(helper, keeper)));

		var station = (SecurityStationBlockEntity) place(helper, SecurityContent.block.get());
		station.placedBy(SecurityNetwork.player(helper, "Owner"));
		station.addTrusted(UUID.randomUUID(), "Friend");
		station.addTrusted(UUID.randomUUID(), "Other");
		station.record(line(IRON));
		station.record(line(GOLD));
		station.setLockdown(true);
		faults.addAll(lost(helper, "station", station,
				station.saveWithFullMetadata(helper.getLevel().registryAccess())));

		BlockEntity queue = place(helper, CraftingQueueContent.block.get());
		faults.addAll(lost(helper, "queue", queue, waiting(helper, queue)));
		check(helper, faults.isEmpty(), faults.size() + ": " + String.join("\n", faults));
		helper.succeed();
	}

	static CompoundTag felling(GameTestHelper helper, HarvestPlanePart plane) {
		plane.getUpgrades().addItems(new ItemStack(FarmingContent.rangeCard.get()));
		CompoundTag felling = save(helper, plane);
		felling.put("tree", encode(helper, BlockPos.CODEC.listOf(), List.of(new BlockPos(1, 2, 3), new BlockPos(1, 3, 3))));
		felling.put("tree_from", encode(helper, BlockPos.CODEC, plane.getBlockEntity().getBlockPos()));
		return felling;
	}

	static CompoundTag used(GameTestHelper helper, CommunityTerminalPart terminal) {
		terminal.publicConfig().setStack(0, new GenericStack(IRON, 1));
		terminal.publicConfig().setStack(3, new GenericStack(GOLD, 1));
		terminal.setLimits(new DailyLimits.Limits(5, 6));
		terminal.record(line(IRON));
		terminal.record(line(GOLD));
		CompoundTag used = save(helper, terminal);
		ListTag usage = new ListTag();
		usage.add(usage(helper));
		usage.add(usage(helper));
		used.put("usage", usage);
		return used;
	}

	/** The same item twice in what a player took: the sum stops at the largest number and stays taken. */
	@SuppressWarnings("unchecked")
	static void hugeUsageStaysTaken(GameTestHelper helper) {
		CommunityTerminalPart terminal = part(helper, Direction.WEST,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		terminal.setLimits(new DailyLimits.Limits(5, 0));
		CompoundTag saved = save(helper, terminal);
		var visitor = SecurityNetwork.player(helper, "Visitor");
		CompoundTag usage = usage(helper);
		usage.put("id", encode(helper, UUIDUtil.CODEC, visitor.getUUID()));
		usage.put("amounts", encode(helper, StoredContents.CODEC, new StoredContents(
				List.of(new StoredContents.Entry(IRON, Long.MAX_VALUE), new StoredContents.Entry(IRON, 4)))));
		ListTag all = new ListTag();
		all.add(usage);
		saved.put("usage", all);
		load(helper, terminal, saved);
		check(helper, terminal.takenToday(visitor) == 7, "the usage was not loaded");
		long allowed = terminal.allowance(visitor, IRON, 1);
		check(helper, allowed == 0, "may still take " + allowed);
		helper.succeed();
	}

	static CompoundTag crafting(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		keeper.setRuleKey(0, IRON);
		keeper.setRuleKey(1, GOLD);
		keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true).withMax(100));
		keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack());
		keeper.store().add(STONE, 4);
		keeper.store().add(GOLD, 4);
		CompoundTag crafting = keeper.saveWithFullMetadata(helper.getLevel().registryAccess());
		Tag two = encode(helper, StoredContents.CODEC, new StoredContents(
				List.of(new StoredContents.Entry(STONE, 4), new StoredContents.Entry(GOLD, 4))));
		crafting.put("outbox", two);
		CompoundTag craft = new CompoundTag();
		craft.put("inputs", two.copy());
		craft.put("outputs", two.copy());
		craft.putBoolean("keep", true);
		craft.putInt("row", 1);
		craft.putInt("progress", 2);
		craft.putInt("duration", 20);
		crafting.put("craft", craft);
		return crafting;
	}

	static CompoundTag waiting(GameTestHelper helper, BlockEntity queue) {
		CompoundTag waiting = queue.saveWithFullMetadata(helper.getLevel().registryAccess());
		waiting.put("queue", encode(helper, QueuedCraft.CODEC.listOf(), List.of(job(1, IRON), job(2, GOLD), job(3, STONE))));
		waiting.putLong("nextId", 4);
		waiting.put("status", encode(helper, ComponentSerialization.CODEC,
				Component.translatable("item.minecraft.stone", GOLD.getDisplayName())));
		waiting.putBoolean("failed", true);
		return waiting;
	}

	private static QueuedCraft job(long id, AEKey key) {
		return new QueuedCraft(id, new GenericStack(key, id), 0, Optional.of(UUID.randomUUID()));
	}

	private static LogEntry<AEKey> line(AEKey key) {
		return LogEntry.move(1, UUID.randomUUID(), "Somebody", LogEntry.Action.TAKE, key, 1);
	}

	/** What a player took from a Community Terminal today, as it is saved. */
	private static CompoundTag usage(GameTestHelper helper) {
		CompoundTag usage = new CompoundTag();
		usage.put("id", encode(helper, UUIDUtil.CODEC, UUID.randomUUID()));
		usage.putLong("day", java.time.LocalDate.now().toEpochDay());
		usage.putLong("total", 7);
		usage.put("amounts", encode(helper, StoredContents.CODEC, new StoredContents(
				List.of(new StoredContents.Entry(IRON, 3), new StoredContents.Entry(GOLD, 4)))));
		return usage;
	}

	private static <T> Tag encode(GameTestHelper helper, com.mojang.serialization.Codec<T> codec, T value) {
		RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		return codec.encodeStart(ops, value).getOrThrow();
	}

	static CompoundTag save(GameTestHelper helper, IPart part) {
		var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
		part.writeToNBT(out);
		return out.buildResult();
	}

	static void load(GameTestHelper helper, IPart part, CompoundTag tag) {
		part.readFromNBT(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
	}

	private static List<String> lost(GameTestHelper helper, String name, IPart part, CompoundTag saved) {
		return named(name, BrokenValues.lostWith(saved, tag -> {
			load(helper, part, tag);
			return save(helper, part);
		}));
	}

	private static List<String> lost(GameTestHelper helper, String name, BlockEntity block, CompoundTag saved) {
		var registries = helper.getLevel().registryAccess();
		return named(name, BrokenValues.lostWith(saved, tag -> {
			// These four are Minecraft's own, without them there is no block entity.
			for (String frame : List.of("id", "x", "y", "z")) {
				tag.put(frame, saved.get(frame).copy());
			}
			return BlockEntity.loadStatic(block.getBlockPos(), block.getBlockState(), tag, registries)
					.saveWithFullMetadata(registries);
		}));
	}

	private static List<String> named(String name, List<String> faults) {
		return faults.stream().map(fault -> name + " " + fault)
				.filter(fault -> MEANT.stream().noneMatch(meant -> fault.matches(meant))).toList();
	}

	private static BlockEntity place(GameTestHelper helper, Block block) {
		helper.setBlock(POS, block);
		return helper.getLevel().getBlockEntity(helper.absolutePos(POS));
	}

	private static <T extends IPart> T part(GameTestHelper helper, Direction side, IPartItem<T> item) {
		BlockPos pos = helper.absolutePos(POS);
		if (PartHelper.getPart(helper.getLevel(), pos, null) == null) {
			PartHelper.setPart(helper.getLevel(), pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		}
		T part = PartHelper.setPart(helper.getLevel(), pos, side, null, item);
		check(helper, part != null, "the part was not placed on " + side);
		return part;
	}

	private HardeningRound45Tests() {
	}
}
