package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;
import java.util.stream.Stream;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;

/** Things only an add-on stores, such as the chemicals of a tech mod. Blocks stand in for them here. */
final class AddonKeyTests {
	private AddonKeyTests() {
	}

	/** An add-on tells AE2 about its tags, so tag rules work on its things as on items. */
	static void tagRules(GameTestHelper helper) {
		KeyRuleFilter exact = only("#minecraft:logs");
		check(helper, exact.allows(new BlockKey(Blocks.OAK_LOG)), "an exact tag missed an add-on's key");
		check(helper, !exact.allows(new BlockKey(Blocks.STONE)), "an exact tag took an untagged key");
		KeyRuleFilter wildcard = only("#minecraft:*_logs");
		check(helper, wildcard.allows(new BlockKey(Blocks.OAK_LOG)), "a wildcard missed an add-on's key");
		check(helper, !wildcard.allows(new BlockKey(Blocks.STONE)), "a wildcard took an untagged key");
		check(helper, !only("#minecraft:no_such_tag").allows(new BlockKey(Blocks.OAK_LOG)), "an unknown tag matched");
		helper.succeed();
	}

	private static KeyRuleFilter only(String tag) {
		return new KeyRuleFilter(new RuleFilter(List.of(Rule.of(RuleKind.TAG, tag, true)), false));
	}

	private static final class BlockKeys extends AEKeyType {
		static final BlockKeys TYPE = new BlockKeys();

		private BlockKeys() {
			super(AppliedSynapse.id("test_blocks"), BlockKey.class, Component.literal("Blocks"));
		}

		@Override
		public Stream<TagKey<?>> getTagNames() {
			return BuiltInRegistries.BLOCK.getTagNames().map(tag -> tag);
		}

		@Override
		public MapCodec<? extends AEKey> codec() {
			throw new UnsupportedOperationException();
		}

		@Override
		public AEKey readFromPacket(RegistryFriendlyByteBuf input) {
			throw new UnsupportedOperationException();
		}
	}

	private static final class BlockKey extends AEKey {
		private final Block block;

		BlockKey(Block block) {
			this.block = block;
		}

		@Override
		@SuppressWarnings("unchecked")
		public boolean isTagged(TagKey<?> tag) {
			return block.defaultBlockState().is((TagKey<Block>) tag);
		}

		@Override
		public AEKeyType getType() {
			return BlockKeys.TYPE;
		}

		@Override
		public AEKey dropSecondary() {
			return this;
		}

		@Override
		public Object getPrimaryKey() {
			return block;
		}

		@Override
		public ResourceLocation getId() {
			return BuiltInRegistries.BLOCK.getKey(block);
		}

		@Override
		protected Component computeDisplayName() {
			return block.getName();
		}

		@Override
		public boolean hasComponents() {
			return false;
		}

		@Override
		public net.minecraft.nbt.CompoundTag toTag(net.minecraft.core.HolderLookup.Provider registries) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void writeToPacket(RegistryFriendlyByteBuf data) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {
			throw new UnsupportedOperationException();
		}
	}
}
