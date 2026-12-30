package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.queue.CraftingQueueRules;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.core.security.SecuritySettings;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.QueueFallback;
import com.fiw.synapse.crafting.queue.QueuedCraft;
import com.fiw.synapse.encrypted.CellOwner;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.filter.RuleFilterCodecs;
import com.fiw.synapse.security.LogCodecs;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.LevelResource;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;

/** Hardening round 13: sizes the network refuses, broken saves and files, and tags that change. */
final class OddInputSavesTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/** Lowercasing a letter such as U+0130 makes it longer: the rule must still fit in its own packet. */
	static void ruleTextFitsItsPacket(GameTestHelper helper) {
		RuleFilter filter = new RuleFilter(
				List.of(Rule.of(RuleKind.ITEM, "\u0130".repeat(Rule.MAX_TEXT), true)), false);
		check(helper, roundTrip(helper, RuleFilterCodecs.STREAM_CODEC, filter).equals(filter), "the rule changed");
		helper.succeed();
	}

	/** The longest log the config allows reaches the client: vanilla refuses NBT packets over 2 MiB. */
	static void longestLogFitsItsPacket(GameTestHelper helper) {
		UUID player = UUID.randomUUID();
		List<LogEntry<AEKey>> lines = new ArrayList<>();
		for (int i = 0; i < SecuritySettings.MAX_LOG - 1; i++) {
			lines.add(LogEntry.move(i, player, "Somebody", LogEntry.Action.TAKE, STONE, 64));
		}
		lines.add(LogEntry.craft(-1, player, "Somebody", IRON, Long.MAX_VALUE, UUID.randomUUID()));
		check(helper, roundTrip(helper, LogCodecs.ENTRIES_STREAM, lines).equals(lines), "the log changed");
		helper.succeed();
	}

	/** An Encrypted Storage Cell whose owner has no saved name keeps its contents and its owner. */
	static void cellOwnerWithoutName(GameTestHelper helper) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		UUID owner = UUID.randomUUID();
		CompoundTag ownerTag = new CompoundTag();
		ownerTag.put("id", UUIDUtil.CODEC.encodeStart(ops, owner).getOrThrow());
		CompoundTag components = new CompoundTag();
		components.put("applied_synapse:cell_owner", ownerTag);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", BuiltInRegistries.ITEM.getKey(EncryptedContent.item.get()).toString());
		tag.putInt("count", 1);
		tag.put("components", components);
		ItemStack stack = ItemStack.CODEC.parse(ops, tag).result().orElse(ItemStack.EMPTY);
		check(helper, !stack.isEmpty(), "the cell was lost");
		CellOwner read = stack.get(EncryptedContent.owner.get());
		check(helper, read != null && read.id().equals(owner), "the owner was lost: " + read);
		helper.succeed();
	}

	/** Saved jobs with no amount, a repeated id or an id at the end of the range still give a queue that works. */
	static void queueOddJobs(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, CraftingQueueContent.block.get());
		var registries = helper.getLevel().registryAccess();
		var ops = registries.createSerializationContext(NbtOps.INSTANCE);
		var queue = helper.getBlockEntity(pos, CraftingQueueBlockEntity.class);
		CompoundTag saved = queue.saveWithFullMetadata(registries);
		ListTag jobs = new ListTag();
		for (QueuedCraft job : List.of(job(Long.MAX_VALUE, 1), job(3, 0), job(3, -4), job(7, 2), job(7, 3), job(-5, 4))) {
			jobs.add(QueuedCraft.CODEC.encodeStart(ops, job).getOrThrow());
		}
		saved.put("queue", jobs);
		var loaded = (CraftingQueueBlockEntity) BlockEntity.loadStatic(queue.getBlockPos(), queue.getBlockState(),
				saved, registries);
		check(helper, loaded != null, "the save did not load");
		check(helper, loaded.queue().stream().map(QueuedCraft::amount).toList().equals(List.of(1L, 2L, 3L, 4L)),
				"wrong jobs kept: " + loaded.queue());
		check(helper, loaded.queue().stream().map(QueuedCraft::id).distinct().count() == 4,
				"two jobs share an id: " + loaded.queue());
		long nextId = loaded.saveWithFullMetadata(registries).getLongOr("nextId", 0);
		check(helper, loaded.queue().stream().allMatch(job -> job.id() > 0 && job.id() < nextId),
				"next id " + nextId + " is not after " + loaded.queue());
		check(helper, loaded.cancel(loaded.queue().getLast().id()) && loaded.queue().getLast().amount() == 3,
				"the last job could not be cancelled: " + loaded.queue());
		helper.succeed();
	}

	private static QueuedCraft job(long id, long amount) {
		return new QueuedCraft(id, new GenericStack(IRON, amount), 0, java.util.Optional.empty());
	}

	/** AE2's confirm screen takes bigger amounts than the queue: those are not offered to it. */
	static void queueNotOfferedOverItsMaximum(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory()
							.insert(COBBLE, 32, Actionable.MODULATE, IActionSource.empty());
					check(helper, queue.enqueue(STONE, 1), "job 1 refused");
				})
				.thenWaitUntil(() -> check(helper, queue.cpus().busy() == 1, "job 1 did not start"))
				.thenExecute(() -> {
					var grid = CraftingQueueTests.activeGrid(helper, queue);
					check(helper, QueueFallback.queueFor(grid, player, plan(CraftingQueueRules.MAX_AMOUNT)) == queue,
							"the largest amount is not offered");
					check(helper, QueueFallback.queueFor(grid, player, plan(CraftingQueueRules.MAX_AMOUNT + 1)) == null,
							"offered an amount the queue refuses");
				})
				.thenSucceed();
	}

	private static ICraftingPlan plan(long amount) {
		return new ICraftingPlan() {
			@Override
			public GenericStack finalOutput() {
				return new GenericStack(STONE, amount);
			}

			@Override
			public long bytes() {
				return 1;
			}

			@Override
			public boolean simulation() {
				return false;
			}

			@Override
			public boolean multiplePaths() {
				return false;
			}

			@Override
			public KeyCounter usedItems() {
				return new KeyCounter();
			}

			@Override
			public KeyCounter emittedItems() {
				return new KeyCounter();
			}

			@Override
			public KeyCounter missingItems() {
				return new KeyCounter();
			}

			@Override
			public Map<IPatternDetails, Long> patternTimes() {
				return Map.of();
			}
		};
	}

	/** A saved craft with an endless duration would hold the Stock Keeper and its ingredients for good. */
	static void stockKeeperEndlessCraft(GameTestHelper helper) {
		craftEnds(helper, Integer.MAX_VALUE, Integer.MIN_VALUE);
	}

	/** Progress saved at the end of the range must not wrap below zero on the next tick. */
	static void stockKeeperFullProgress(GameTestHelper helper) {
		craftEnds(helper, Integer.MAX_VALUE, Integer.MAX_VALUE);
	}

	private static void craftEnds(GameTestHelper helper, int duration, int progress) {
		StockKeeperBlockEntity keeper = StockCraftTests.slowKeeper(helper);
		StockKeeperBlockEntity[] loaded = new StockKeeperBlockEntity[1];
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> StockCraftTests.start(helper, keeper))
				.thenIdle(5)
				.thenExecute(() -> {
					check(helper, keeper.crafterBusy(), "not crafting");
					var level = helper.getLevel();
					BlockPos pos = keeper.getBlockPos();
					CompoundTag saved = keeper.saveWithFullMetadata(level.registryAccess());
					CompoundTag craft = saved.getCompoundOrEmpty("craft");
					craft.putInt("duration", duration);
					craft.putInt("progress", progress);
					level.removeBlockEntity(pos);
					loaded[0] = (StockKeeperBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), saved,
							level.registryAccess());
					level.setBlockEntity(loaded[0]);
				})
				.thenWaitUntil(() -> check(helper, !loaded[0].crafterBusy()
						&& loaded[0].store().count(AEItemKey.of(Items.IRON_BLOCK)) == 1, "the craft never ends"))
				.thenSucceed();
	}

	/** After a datapack reload a tag rule answers from the new tags, also when a tag is now empty. */
	static void tagRulesFollowAReload(GameTestHelper helper) {
		KeyRuleFilter filter = new KeyRuleFilter(new RuleFilter(
				List.of(Rule.of(RuleKind.TAG, "#applied_synapse:reload_test", true)), false));
		var holder = (Holder.Reference<Item>) BuiltInRegistries.ITEM.wrapAsHolder(Items.DEBUG_STICK);
		List<TagKey<Item>> before = holder.tags().toList();
		List<TagKey<Item>> tagged = new ArrayList<>(before);
		tagged.add(TagKey.create(BuiltInRegistries.ITEM.key(),
				Identifier.fromNamespaceAndPath("applied_synapse", "reload_test")));
		AEItemKey key = AEItemKey.of(Items.DEBUG_STICK);
		check(helper, !filter.allows(key), "allowed before the tag exists");
		try {
			reloadTags(helper, holder, tagged);
			check(helper, filter.allows(key), "still answers from the tags before the reload");
		} finally {
			reloadTags(helper, holder, before);
		}
		check(helper, !filter.allows(key), "still allowed once the tag is empty");
		helper.succeed();
	}

	/** Binds the tags as the game does (that method is not public) and tells the mod. */
	private static void reloadTags(GameTestHelper helper, Holder.Reference<Item> holder,
			Collection<TagKey<Item>> tags) {
		try {
			var bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
			bind.setAccessible(true);
			bind.invoke(holder, tags);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		// The client form of the event: listeners of the server form would expect a full reload.
		NeoForge.EVENT_BUS.post(new TagsUpdatedEvent.ClientPacketReceived(
				helper.getLevel().getServer().registryAccess(), true));
	}

	/** Changing one toggle by command must not wipe the disables in a file the server could not read. */
	static void brokenToggleFileIsKept(GameTestHelper helper) {
		Path file = helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("serverconfig")
				.resolve("applied_synapse_toggles.json");
		Path backup = file.resolveSibling("applied_synapse_toggles.json.bak");
		String broken = "{ \"me_ring\": false \"holo_terminal\": false }";
		String typo = "{ \"me_rng\": false }";
		try {
			for (String text : List.of(broken, typo)) {
				Files.deleteIfExists(backup);
				Files.writeString(file, text);
				FeatureToggleManager.reload();
				check(helper, Files.readString(file).equals(text), "the reload rewrote the file");
				FeatureToggleManager.setEnabled("pufferfish_plush", true);
				check(helper, Files.exists(backup) && Files.readString(backup).equals(text),
						"the admin's file is gone: " + text);
				check(helper, FeatureToggleManager.reload(), "the new file does not load");
			}
			Files.deleteIfExists(backup);
			FeatureToggleManager.setEnabled("pufferfish_plush", true);
			check(helper, !Files.exists(backup), "a good file was backed up too");
		} catch (IOException e) {
			throw new IllegalStateException(e);
		} finally {
			FeatureToggleManager.setEnabled("pufferfish_plush", true);
		}
		helper.succeed();
	}

	private static <T> T roundTrip(GameTestHelper helper, StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
		var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(),
				ConnectionType.NEOFORGE);
		try {
			codec.encode(buffer, value);
			return codec.decode(buffer);
		} finally {
			buffer.release();
		}
	}

	private OddInputSavesTests() {
	}
}
