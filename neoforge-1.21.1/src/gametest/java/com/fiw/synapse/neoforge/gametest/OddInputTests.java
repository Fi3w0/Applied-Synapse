package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.bus.RuleBusPayload;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.farming.CropOverride;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.Waypoint;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

/**
 * Hardening round 5: numbers out of range and unreadable values in saved items, saved blocks
 * and datapacks. One bad value must not cost the whole item, and must not reach the network.
 */
final class OddInputTests {
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey DIRT = AEItemKey.of(Items.DIRT);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/**
	 * A Rule Filter saved with a rule this version cannot read (a kind it does not know, say from a
	 * newer version) still loads, keeping the rules it can read. Before, the item was dropped.
	 */
	static void ruleFilterUnknownKind(GameTestHelper helper) {
		CompoundTag filter = new CompoundTag();
		ListTag rules = new ListTag();
		rules.add(rule("tag", "#c:ingots"));
		rules.add(rule("from_the_future", "x"));
		rules.add(rule("mod", "minecraft"));
		filter.put("rules", rules);
		ItemStack stack = decode(helper, BuiltInRegistries.ITEM.getKey(FilterContent.item.get()).toString(),
				"applied_synapse:rule_filter", filter);
		check(helper, !stack.isEmpty(), "a Rule Filter with one unknown rule kind was lost");
		RuleFilter loaded = stack.get(FilterContent.data.get());
		check(helper, loaded != null && loaded.rules().size() == 2
				&& loaded.rules().get(0).kind() == RuleKind.TAG && loaded.rules().get(1).kind() == RuleKind.MOD,
				"readable rules not kept: " + (loaded == null ? "none" : loaded.rules()));
		helper.succeed();
	}

	/** A Regulator Card saved with a limit above today's maximum keeps the card, at the maximum. */
	static void regulatorOverMax(GameTestHelper helper) {
		ItemStack stack = decode(helper, BuiltInRegistries.ITEM.getKey(CardContent.regulator.get()).toString(),
				"applied_synapse:regulator_limit", IntTag.valueOf(RegulatorCardItem.MAX_LIMIT + 1));
		check(helper, !stack.isEmpty(), "a Regulator Card with a limit over the maximum was lost");
		check(helper, RegulatorCardItem.limit(stack) == RegulatorCardItem.MAX_LIMIT,
				"limit not capped: " + RegulatorCardItem.limit(stack));
		ItemStack negative = decode(helper, BuiltInRegistries.ITEM.getKey(CardContent.regulator.get()).toString(),
				"applied_synapse:regulator_limit", IntTag.valueOf(-5));
		check(helper, !negative.isEmpty() && RegulatorCardItem.limit(negative) == 0,
				"a negative limit lost the card or stayed negative");
		helper.succeed();
	}

	/** A ring with a too long waypoint name, or more waypoints than allowed, keeps the ring. */
	static void ringWaypointsOverLimits(GameTestHelper helper) {
		ListTag list = new ListTag();
		for (int i = 0; i < Waypoint.MAX + 4; i++) {
			CompoundTag point = new CompoundTag();
			point.putString("name", (i == 0 ? "x".repeat(Waypoint.MAX_NAME + 10) : "p" + i));
			CompoundTag pos = new CompoundTag();
			pos.putString("dimension", "minecraft:overworld");
			pos.putIntArray("pos", new int[] {i, 64, 0});
			point.put("pos", pos);
			list.add(point);
		}
		ItemStack stack = decode(helper, BuiltInRegistries.ITEM.getKey(RingContent.ring.get()).toString(),
				"applied_synapse:ring_waypoints", list);
		check(helper, !stack.isEmpty(), "a ring with waypoints over the limits was lost");
		List<Waypoint> points = stack.get(RingContent.waypoints.get());
		check(helper, points != null && points.size() == Waypoint.MAX,
				"waypoints not cut to the maximum: " + (points == null ? "none" : points.size()));
		check(helper, points.getFirst().name().length() == Waypoint.MAX_NAME && points.get(1).name().equals("p1"),
				"long name not cut: " + points.getFirst().name());
		helper.succeed();
	}

	/** Ring settings with one value of the wrong type keep the ring and the settings that can be read. */
	static void ringOptionsWrongTypes(GameTestHelper helper) {
		String ring = BuiltInRegistries.ITEM.getKey(RingContent.ring.get()).toString();
		CompoundTag options = new CompoundTag();
		ListTag disabled = new ListTag();
		disabled.add(StringTag.valueOf(RingCard.AUTO_FEED.id()));
		disabled.add(StringTag.valueOf("3")); // Mixed types cannot be encoded in 1.21.1 lists.
		options.put("disabled", disabled);
		options.putString("tipped_arrows", "yes");
		ItemStack stack = decode(helper, ring, "applied_synapse:ring_options", options);
		check(helper, !stack.isEmpty(), "a ring with one unreadable setting was lost");
		check(helper, !MeRingItem.options(stack).enabled(RingCard.AUTO_FEED)
				&& MeRingItem.options(stack).enabled(RingCard.RECHARGE) && !MeRingItem.options(stack).tippedArrows(),
				"readable settings not kept: " + MeRingItem.options(stack));
		helper.succeed();
	}

	/**
	 * Saved Stock Keeper contents with a zero, a negative or two amounts that add past the largest
	 * long never show the network a count of zero or less.
	 */
	static void stockKeeperOddAmounts(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, StockContent.block.get());
		var registries = helper.getLevel().registryAccess();
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(pos));
		CompoundTag saved = keeper.saveWithFullMetadata(registries);
		ListTag stored = new ListTag();
		stored.add(entry(registries, STONE, -5));
		stored.add(entry(registries, DIRT, 0));
		stored.add(entry(registries, IRON, Long.MAX_VALUE));
		stored.add(entry(registries, IRON, Long.MAX_VALUE));
		saved.put("stored", stored);
		var loaded = (StockKeeperBlockEntity) BlockEntity.loadStatic(pos, keeper.getBlockState(), saved, registries);
		check(helper, loaded != null, "the save did not load");
		KeyCounter shown = new KeyCounter();
		loaded.store().getAvailableStacks(shown);
		boolean nonPositive = false;
		for (var shownEntry : shown) {
			nonPositive |= shownEntry.getLongValue() <= 0;
		}
		check(helper, !nonPositive && shown.get(STONE) == 0 && shown.get(DIRT) == 0,
				"zero or negative amounts reach the network: " + loaded.store().entries());
		check(helper, loaded.store().count(IRON) == Long.MAX_VALUE,
				"two huge amounts wrapped around: " + loaded.store().count(IRON));
		helper.succeed();
	}

	/**
	 * A crop override with a minimum of 0 or less would call a just planted crop mature and break it
	 * every check. The datapack entry is refused instead.
	 */
	static void cropOverrideMinimum(GameTestHelper helper) {
		for (int min : new int[] {0, -3}) {
			JsonObject json = new JsonObject();
			json.addProperty("property", "age");
			json.addProperty("min", min);
			check(helper, CropOverride.CODEC.parse(JsonOps.INSTANCE, json).isError(),
					"crop override with min " + min + " was accepted");
		}
		JsonObject ok = new JsonObject();
		ok.addProperty("property", "age");
		ok.addProperty("min", 7);
		check(helper, CropOverride.CODEC.parse(JsonOps.INSTANCE, ok).isSuccess(), "a valid crop override was refused");
		helper.succeed();
	}

	private static CompoundTag rule(String kind, String text) {
		CompoundTag tag = new CompoundTag();
		tag.putString("kind", kind);
		tag.putString("text", text);
		return tag;
	}

	/** Reads an item stack the way a chest or a player inventory loads one. */
	private static ItemStack decode(GameTestHelper helper, String itemId, String componentId, Tag component) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", itemId);
		tag.putInt("count", 1);
		CompoundTag components = new CompoundTag();
		components.put(componentId, component);
		tag.put("components", components);
		return ItemStack.CODEC.parse(ops, tag).result().orElse(ItemStack.EMPTY);
	}

	private static CompoundTag entry(HolderLookup.Provider registries, AEItemKey key, long amount) {
		var ops = registries.createSerializationContext(NbtOps.INSTANCE);
		CompoundTag entry = new CompoundTag();
		entry.put("key", AEItemKey.CODEC.encodeStart(ops, key).getOrThrow());
		entry.putLong("amount", amount);
		return entry;
	}

	private OddInputTests() {
	}

	/** A forged packet with an unknown button number fails to read, so nothing guesses what it meant. */
	static void packetUnknownButton(GameTestHelper helper) {
		var codec = EnumCodecs.of(RuleBusPayload.Op.class);
		for (var op : RuleBusPayload.Op.values()) {
			ByteBuf buffer = Unpooled.buffer();
			codec.encode(buffer, op);
			check(helper, codec.decode(buffer) == op, op + " changed on the way");
		}
		for (int forged : new int[] { -1, RuleBusPayload.Op.values().length, Integer.MAX_VALUE }) {
			ByteBuf buffer = Unpooled.buffer();
			ByteBufCodecs.VAR_INT.encode(buffer, forged);
			try {
				helper.fail("button " + forged + " was read as " + codec.decode(buffer));
			} catch (DecoderException expected) {
				// What the connection turns into a disconnect.
			}
		}
		helper.succeed();
	}
}
