package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.QueuedCraft;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingOptions;
import com.fiw.synapse.ring.Waypoint;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.config.Settings;
import appeng.api.config.SortOrder;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Hardening round 43: what a player sets is written with the next save of the world. */
final class HardeningRound43Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final BlockPos POS = new BlockPos(1, 1, 1);

	/** Makes changes at one place and notes those that leave the chunk marked as saved. */
	static final class Changes {
		private final GameTestHelper helper;
		private final List<String> lost = new ArrayList<>();

		Changes(GameTestHelper helper) {
			this.helper = helper;
		}

		/** Minecraft writes only chunks marked as changed: a quiet one would forget the setting. */
		void make(String what, Runnable change) {
			make(POS, what, change);
		}

		void make(BlockPos at, String what, Runnable change) {
			var chunk = helper.getLevel().getChunkAt(helper.absolutePos(at));
			chunk.setUnsaved(false);
			change.run();
			if (!chunk.isUnsaved()) {
				lost.add(what);
			}
		}

		void done() {
			check(helper, lost.isEmpty(), "not written with the world: " + lost);
			helper.succeed();
		}
	}

	/** Every setting of the cable parts, on a cable without power, where nothing else marks the chunk. */
	@SuppressWarnings("unchecked")
	static void partSettingsMarkTheChunk(GameTestHelper helper) {
		Changes changes = new Changes(helper);
		AnalogLevelEmitterPart emitter = part(helper, Direction.UP,
				(IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
		changes.make("emitter filter", () -> emitter.getConfig().setStack(0, new GenericStack(IRON, 1)));
		changes.make("emitter bounds", () -> emitter.setBounds(3, 9));
		changes.make("emitter name", () -> PartTarget.rename(emitter, "Iron"));
		CraftingWatchdogPart watchdog = part(helper, Direction.DOWN,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		changes.make("watchdog filter", () -> watchdog.getConfig().setStack(0, new GenericStack(IRON, 1)));
		changes.make("watchdog filter taken out", () -> watchdog.getConfig().setStack(0, null));
		changes.make("watchdog time", () -> watchdog.setSeconds(77));
		RuleImportBusPart bus = part(helper, Direction.NORTH, (IPartItem<RuleImportBusPart>) BusContent.importBus.get());
		changes.make("bus bound", () -> bus.setPriority(4));
		changes.make("bus bound switch", () -> bus.setBoundEnabled(true));
		changes.make("bus card", () -> bus.getUpgrades().addItems(AEItems.SPEED_CARD.stack()));
		RuleStorageBusPart storage = part(helper, Direction.SOUTH,
				(IPartItem<RuleStorageBusPart>) BusContent.storageBus.get());
		changes.make("storage bus priority", () -> storage.setPriority(4));
		HarvestPlanePart plane = part(helper, Direction.EAST, (IPartItem<HarvestPlanePart>) FarmingContent.plane.get());
		changes.make("plane card", () -> plane.getUpgrades().addItems(new ItemStack(FarmingContent.rangeCard.get())));
		CommunityTerminalPart terminal = part(helper, Direction.WEST,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		changes.make("public item", () -> terminal.publicConfig().setStack(0, new GenericStack(IRON, 1)));
		changes.make("daily limits", () -> terminal.setLimits(new DailyLimits.Limits(5, 6)));
		changes.make("terminal log", () -> terminal.record(line()));
		changes.make("terminal sorting", () -> terminal.getConfigManager().putSetting(Settings.SORT_BY, SortOrder.AMOUNT));
		changes.done();
	}

	/** The same for the blocks. */
	static void blockSettingsMarkTheChunk(GameTestHelper helper) {
		Changes changes = new Changes(helper);
		helper.setBlock(POS, StockContent.block.get());
		var keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(POS));
		changes.make("rule", () -> keeper.setRuleKey(0, IRON));
		changes.make("rule target", () -> keeper.setRuleTarget(0, 5));
		changes.make("rule options", () -> keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true)));
		changes.make("keeper card", () -> keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack()));
		changes.make("rules from a Memory Card", () -> keeper.restoreRules(keeper.rules().snapshot()));

		helper.setBlock(POS, SecurityContent.block.get());
		var station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(POS));
		UUID friend = UUID.randomUUID();
		changes.make("owner", () -> station.placedBy(SecurityNetwork.player(helper, "Owner")));
		changes.make("trust", () -> station.addTrusted(friend, "Friend"));
		changes.make("trust taken away", () -> station.removeTrusted(friend));
		changes.make("lockdown", () -> station.setLockdown(true));
		changes.make("station log", () -> station.record(line()));

		helper.setBlock(POS, HoloContent.block.get());
		var holo = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(POS));
		changes.make("hologram sorting", () -> holo.getConfigManager().putSetting(Settings.SORT_BY, SortOrder.AMOUNT));
		changes.make("hologram items or fluids", () -> holo.getKeyTypeSelection().setEnabled(AEKeyType.items(), false));

		var queue = queueWithJobs(helper);
		changes.make("job moved", () -> queue.move(2, -1));
		changes.make("job cancelled", () -> queue.cancel(1));
		changes.make("queue cleared", queue::clearQueue);
		changes.done();
	}

	/**
	 * Minecraft throws a whole stack away when one of its components cannot be read. One value inside the
	 * data of a card, a ring or a full Stock Keeper with the wrong type must cost that value, not the item.
	 */
	static void itemsOutliveABrokenValue(GameTestHelper helper) {
		ItemStack filter = BusNetwork.filterCard(true, Rule.of(RuleKind.ITEM, "minecraft:stone", false),
				Rule.of(RuleKind.TAG, "#c:ingots", true));
		ItemStack regulator = new ItemStack(CardContent.regulator.get());
		RegulatorCardItem.setLimit(regulator, 12);
		ItemStack ring = new ItemStack(RingContent.ring.get());
		ring.set(RingContent.options.get(), new RingOptions(Set.of("me_hud_card"), true));
		ring.set(RingContent.waypoints.get(),
				List.of(new Waypoint("Base", GlobalPos.of(helper.getLevel().dimension(), BlockPos.ZERO))));
		ItemStack keeper = new ItemStack(StockContent.block.get());
		keeper.set(StockContent.storedContents.get(), new StoredContents(List.of(new StoredContents.Entry(IRON, 5))));
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		List<String> lost = new ArrayList<>();
		for (ItemStack stack : List.of(filter, regulator, ring, keeper)) {
			CompoundTag saved = (CompoundTag) ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
			CompoundTag components = saved.getCompound("components");
			check(helper, !components.isEmpty(), stack + " has nothing saved");
			for (String component : components.getAllKeys()) {
				if (!component.startsWith("applied_synapse:")) {
					continue;
				}
				List<Tag> copies = broken(components.get(component));
				// The first is a component of another type altogether, with nothing left in it to keep.
				for (Tag broken : copies.subList(1, copies.size())) {
					CompoundTag copy = saved.copy();
					copy.getCompound("components").put(component, broken);
					if (ItemStack.CODEC.parse(ops, copy).result().isEmpty()) {
						lost.add(component + broken);
					}
				}
			}
		}
		check(helper, lost.isEmpty(), "the whole item is lost: " + lost);
		helper.succeed();
	}

	/** Copies of a tag, each with one value in it replaced by one of another type. */
	static List<Tag> broken(Tag tag) {
		List<Tag> all = new ArrayList<>();
		all.add(tag instanceof StringTag ? IntTag.valueOf(-7) : StringTag.valueOf("x"));
		if (tag instanceof CompoundTag compound) {
			for (String key : compound.getAllKeys()) {
				for (Tag inner : broken(compound.get(key))) {
					CompoundTag copy = compound.copy();
					copy.put(key, inner);
					all.add(copy);
				}
			}
		} else if (tag instanceof ListTag list) {
			for (int i = 0; i < list.size(); i++) {
				for (Tag inner : broken(list.get(i))) {
					// Only single-entry lists can change element type in this NBT format.
					if (list.size() > 1 && inner.getId() != list.getElementType()) {
						continue;
					}
					ListTag copy = list.copy();
					copy.remove(i);
					copy.add(inner);
					all.add(copy);
				}
			}
		}
		return all;
	}

	private static LogEntry<AEKey> line() {
		return LogEntry.move(1, UUID.randomUUID(), "Somebody", LogEntry.Action.TAKE, IRON, 1);
	}

	private static CraftingQueueBlockEntity queueWithJobs(GameTestHelper helper) {
		helper.setBlock(POS, CraftingQueueContent.block.get());
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos pos = helper.absolutePos(POS);
		CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata(registries);
		ListTag jobs = new ListTag();
		for (long id = 1; id <= 3; id++) {
			jobs.add(QueuedCraft.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
					new QueuedCraft(id, new GenericStack(IRON, id), 0, Optional.empty())).getOrThrow());
		}
		saved.put("queue", jobs);
		level.removeBlockEntity(pos);
		level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries));
		return CraftingQueueBlockEntity.class.cast(helper.getBlockEntity(POS));
	}

	static <T extends IPart> T part(GameTestHelper helper, Direction side, IPartItem<T> item) {
		return part(helper, side, item, POS);
	}

	static <T extends IPart> T part(GameTestHelper helper, Direction side, IPartItem<T> item, BlockPos at) {
		BlockPos pos = helper.absolutePos(at);
		if (PartHelper.getPart(helper.getLevel(), pos, null) == null) {
			PartHelper.setPart(helper.getLevel(), pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		}
		T part = PartHelper.setPart(helper.getLevel(), pos, side, null, item);
		check(helper, part != null, "the part was not placed on " + side);
		return part;
	}

	private HardeningRound43Tests() {
	}
}
