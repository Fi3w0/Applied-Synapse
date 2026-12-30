package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.AutomationNetwork.check;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.encrypted.CellOwner;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

/** Hardening round 51: a mod that is gone for one start of the server and then back. */
final class HardeningRound51Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final BlockPos POS = new BlockPos(1, 1, 1);
	private static final String HERE = "minecraft:";
	private static final String GONE = "gone_mod:";
	private static final List<String> MISSING = List.of("gold_ingot", "water");

	/**
	 * Gold and water stand for things of a mod that is gone. Minecraft 1.20.1 and AE2 15 drop those wherever they
	 * are, and so do we. Everything that stands beside them has to stay as it was.
	 */
	@SuppressWarnings("unchecked")
	static void aMissingModCostsNothingElse(GameTestHelper helper) {
		List<String> faults = new ArrayList<>();
		AnalogLevelEmitterPart emitter = part(helper, Direction.UP,
				(IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
		emitter.getConfig().setStack(0, new GenericStack(GOLD, 1));
		faults.addAll(changed(helper, "emitter", emitter, HardeningRound45Tests.save(helper, emitter)));
		RuleImportBusPart bus = part(helper, Direction.NORTH, (IPartItem<RuleImportBusPart>) BusContent.importBus.get());
		bus.holdBack(IRON, 5);
		bus.holdBack(GOLD, 6);
		faults.addAll(changed(helper, "bus", bus, HardeningRound45Tests.save(helper, bus)));
		CommunityTerminalPart terminal = part(helper, Direction.WEST,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		faults.addAll(changed(helper, "terminal", terminal, HardeningRound45Tests.used(helper, terminal)));

		var keeper = (StockKeeperBlockEntity) place(helper, StockContent.block.get());
		keeper.store().add(AEFluidKey.of(Fluids.WATER), 1000);
		faults.addAll(changed(helper, "keeper", keeper, HardeningRound45Tests.crafting(helper, keeper)));
		BlockEntity queue = place(helper, CraftingQueueContent.block.get());
		faults.addAll(changed(helper, "queue", queue, HardeningRound45Tests.waiting(helper, queue)));
		var station = (SecurityStationBlockEntity) place(helper, SecurityContent.block.get());
		station.placedBy(SecurityNetwork.player(helper, "Owner"));
		station.record(LogEntry.move(1, UUID.randomUUID(), "Somebody", LogEntry.Action.TAKE, GOLD, 1));
		faults.addAll(changed(helper, "station", station,
				station.saveWithFullMetadata()));
		check(helper, faults.isEmpty(), String.join(" | ", faults));
		helper.succeed();
	}

	/** The name in an Encrypted Storage Cell is only shown. One that cannot be read must not cost the cell's items. */
	static void cellOutlivesABrokenOwnerName(GameTestHelper helper) {
		UUID owner = UUID.randomUUID();
		ItemStack cell = EncryptedCellTests.sealedWithIron(100);
		EncryptedContent.owner.set(cell, new CellOwner(owner, "Owner"));
		var ops = NbtOps.INSTANCE;
		CompoundTag saved = (CompoundTag) ItemStack.CODEC.encodeStart(ops, cell).result().orElseThrow();
		CompoundTag savedOwner = saved.getCompound("tag").getCompound("applied_synapse:cell_owner");
		check(helper, savedOwner.contains("name"), "no owner's name in " + saved);
		savedOwner.putInt("name", -7);
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).result().orElse(ItemStack.EMPTY);
		check(helper, !loaded.isEmpty(), "the whole cell is lost");
		check(helper, EncryptedContent.owner.get(loaded).id().equals(owner), "the cell lost its owner");
		check(helper, EncryptedContent.sealedCell.get(loaded).equals(EncryptedContent.sealedCell.get(cell)),
				"the cell lost its items");
		helper.succeed();
	}

	private static List<String> changed(GameTestHelper helper, String name, IPart part, CompoundTag saved) {
		return changed(name, saved, tag -> {
			HardeningRound45Tests.load(helper, part, tag);
			return HardeningRound45Tests.save(helper, part);
		});
	}

	private static List<String> changed(GameTestHelper helper, String name, BlockEntity block, CompoundTag saved) {
		var registries = helper.getLevel().registryAccess();
		return changed(name, saved, tag -> BlockEntity
				.loadStatic(block.getBlockPos(), block.getBlockState(), tag).saveWithFullMetadata());
	}

	/** What each value of the save became over the starts without the mod and the one with it again. */
	private static List<String> changed(String name, CompoundTag saved, UnaryOperator<CompoundTag> restart) {
		CompoundTag without = (CompoundTag) renamed(saved, HERE, GONE);
		if (without.equals(saved)) {
			return List.of(name + " has no such item in its save");
		}
		CompoundTag twice = restart.apply(restart.apply(without));
		CompoundTag back = restart.apply((CompoundTag) renamed(twice, GONE, HERE));
		List<String> faults = new ArrayList<>();
		for (String key : saved.getAllKeys()) {
			if (!keeps(without.get(key), back.get(key))) {
				faults.add(name + " " + key + ": " + saved.get(key) + " became " + back.get(key));
			}
		}
		return faults;
	}

	/** Whether all of a save that names nothing of the missing mod is still there. */
	private static boolean keeps(Tag saved, Tag now) {
		if (!saved.toString().contains(GONE)) {
			return now != null && BrokenValues.same(saved, now);
		}
		if (saved instanceof CompoundTag compound && !compound.contains("key") && !compound.contains("stack")
				&& !compound.contains("id", Tag.TAG_STRING)) {
			return now instanceof CompoundTag left
					&& compound.getAllKeys().stream().allMatch(key -> keeps(compound.get(key), left.get(key)));
		}
		if (saved instanceof ListTag list) {
			return list.stream().filter(entry -> !entry.toString().contains(GONE) && !entry.equals(new CompoundTag()))
					.allMatch(entry -> now instanceof ListTag left
							&& left.stream().anyMatch(other -> BrokenValues.same(entry, other)));
		}
		return true;
	}

	private static Tag renamed(Tag tag, String from, String to) {
		if (tag instanceof CompoundTag compound) {
			CompoundTag copy = new CompoundTag();
			compound.getAllKeys().forEach(key -> copy.put(key, renamed(compound.get(key), from, to)));
			return copy;
		}
		if (tag instanceof ListTag list) {
			ListTag copy = new ListTag();
			list.forEach(entry -> copy.add(renamed(entry, from, to)));
			return copy;
		}
		return MISSING.stream().anyMatch(id -> tag.equals(StringTag.valueOf(from + id)))
				? StringTag.valueOf(tag.getAsString().replace(from, to)) : tag.copy();
	}

	private static BlockEntity place(GameTestHelper helper, Block block) {
		helper.setBlock(POS, block);
		return helper.getLevel().getBlockEntity(helper.absolutePos(POS));
	}

	private static <T extends IPart> T part(GameTestHelper helper, Direction side, IPartItem<T> item) {
		return HardeningRound43Tests.part(helper, side, item);
	}

	private HardeningRound51Tests() {
	}
}
