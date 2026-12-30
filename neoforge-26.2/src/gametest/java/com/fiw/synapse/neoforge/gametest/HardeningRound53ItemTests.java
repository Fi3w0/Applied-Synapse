package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.AnalogBounds;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.encrypted.CellOwner;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingOptions;
import com.fiw.synapse.ring.Waypoint;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockRules;
import com.fiw.synapse.stock.StoredContents;

import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;

/** Hardening round 53: one value on an item that cannot be read never costs the item. */
final class HardeningRound53ItemTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);

	/**
	 * A cell that cannot be read is gone, as in a chest or a drive. A Memory Card holds only copied settings, and
	 * to put made-up ones into the next device would be worse than an empty hand. An id of 40,000 letters is one
	 * Minecraft itself reads and then cannot send, for its own items too.
	 */
	private static final Pattern KNOWN = Pattern.compile("cell \\[components, applied_synapse:sealed_cell|memory |.*, dimension]=too long");

	static void itemsOutliveABrokenValue(GameTestHelper helper) {
		List<String> faults = new ArrayList<>();
		items(helper).forEach((name, stack) -> {
			CompoundTag saved = save(helper, stack);
			for (var broken : BrokenValues.copies(saved).entrySet()) {
				if (!broken.getKey().startsWith("[components, " + AppliedSynapse.MOD_ID)) {
					// The item's id, its count and AE2's own values are not ours to read.
					continue;
				}
				String fault = fault(helper, stack, broken.getValue());
				if (fault != null && !KNOWN.matcher(name + " " + broken.getKey()).lookingAt()) {
					faults.add(name + " " + broken.getKey() + " " + fault);
				}
			}
		});
		check(helper, faults.isEmpty(), faults.size() + ": " + String.join("\n", faults));
		helper.succeed();
	}

	/** An owner nobody can read is no reason to hand the cell's items to whoever holds it. */
	static void cellWithBrokenOwnerStaysLocked(GameTestHelper helper) {
		CompoundTag saved = save(helper, items(helper).get("cell"));
		saved.getCompoundOrEmpty("components").putString(AppliedSynapse.MOD_ID + ":cell_owner", "x");
		ItemStack loaded = ItemStack.CODEC
				.parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), saved)
				.result().orElse(ItemStack.EMPTY);
		check(helper, loaded.has(EncryptedContent.sealedCell.get()), "the cell is gone");
		check(helper, !EncryptedCellItem.mayUnseal(loaded, SecurityNetwork.player(helper, "Finder")),
				"anyone may open the cell");
		helper.succeed();
	}

	/** What is wrong with the item after a load, or null. */
	private static String fault(GameTestHelper helper, ItemStack sound, CompoundTag tag) {
		ItemStack loaded = ItemStack.OPTIONAL_CODEC
				.parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), tag)
				.result().orElse(ItemStack.EMPTY);
		if (!loaded.is(sound.getItem())) {
			return "cost the item";
		}
		long lost = sound.getComponents().stream()
				.filter(value -> !loaded.has(value.type()) || !value.value().equals(loaded.get(value.type())))
				.count();
		if (lost > 1) {
			return "cost " + lost + " components";
		}
		var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(),
				ConnectionType.NEOFORGE);
		try {
			ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, loaded);
			// By what is saved of it: AE2 words its note on an item nobody knows anew each time it reads one.
			ItemStack arrived = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
			return BrokenValues.same(save(helper, loaded), save(helper, arrived)) ? null : "arrives changed: " + arrived;
		} catch (RuntimeException e) {
			return "cannot be sent: " + e;
		} finally {
			buffer.release();
		}
	}

	private static CompoundTag save(GameTestHelper helper, ItemStack stack) {
		return (CompoundTag) ItemStack.CODEC
				.encodeStart(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), stack)
				.getOrThrow();
	}

	/** Every item that saves something of ours, with all of it set. */
	private static Map<String, ItemStack> items(GameTestHelper helper) {
		Map<String, ItemStack> items = new LinkedHashMap<>();
		ItemStack filter = new ItemStack(FilterContent.item.get());
		RuleFilterItem.setFilter(filter, new RuleFilter(List.of(Rule.of(RuleKind.TAG, "#c:ingots", true),
				Rule.of(RuleKind.ITEM, "minecraft:stone", false)), true));
		items.put("filter", filter);

		ItemStack regulator = new ItemStack(CardContent.regulator.get());
		RegulatorCardItem.setLimit(regulator, 12);
		items.put("regulator", regulator);

		ItemStack ring = new ItemStack(RingContent.ring.get());
		MeRingItem.cards(ring).addItems(new ItemStack(RingContent.denseEnergyCard.get()));
		MeRingItem.setOptions(ring, new RingOptions(Set.of("auto_feed", "me_hud"), true));
		MeRingItem.setWaypoints(ring, List.of(
				new Waypoint("Home", GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3))),
				new Waypoint("Mine", GlobalPos.of(Level.NETHER, new BlockPos(4, 5, 6)))));
		items.put("ring", ring);

		ItemStack cell = EncryptedCellItem.seal(AEItems.ITEM_CELL_1K.stack());
		cell.set(EncryptedContent.owner.get(), new CellOwner(UUID.randomUUID(), "Owner"));
		items.put("cell", cell);

		ItemStack keeper = new ItemStack(StockContent.block.get());
		keeper.set(StockContent.storedContents.get(), new StoredContents(
				List.of(new StoredContents.Entry(IRON, 3), new StoredContents.Entry(GOLD, 4))));
		items.put("keeper", keeper);

		GridLink link = new GridLink(Level.OVERWORLD, new BlockPos(1, 2, 3));
		ItemStack p2p = new ItemStack(P2PContent.managerCard.get());
		p2p.set(P2PContent.binding.get(), link);
		items.put("p2p", p2p);
		ItemStack scanner = new ItemStack(ScannerContent.scanner.get());
		scanner.set(ScannerContent.link.get(), link);
		items.put("scanner", scanner);

		ItemStack memory = AEItems.MEMORY_CARD.stack();
		memory.set(BusContent.exportedBound.get(), true);
		memory.set(WatchdogContent.exportedSeconds.get(), 30);
		memory.set(EmitterContent.exportedBounds.get(), new AnalogBounds(3, 9));
		StockRules rules = new StockRules();
		rules.setKey(0, IRON);
		rules.setKey(1, GOLD);
		rules.setOptions(1, RuleOptions.NONE.withMax(100));
		memory.set(StockContent.exportedRules.get(), rules.snapshot());
		items.put("memory", memory);
		return items;
	}

	private HardeningRound53ItemTests() {
	}
}
