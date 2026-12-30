package com.fiw.synapse.farming;

import java.util.function.Function;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.HarvestSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.parts.IPartItem;

/** Registry entries and loader hooks of the farming parts, filled by the loader module. */
public final class FarmingContent {
	/** What leaves drop; the Tree Feller picks it up around its trees. */
	static final TagKey<Item> TREE_DROPS = TagKey.create(Registry.ITEM_REGISTRY, AppliedSynapse.id("tree_drops"));
	/** Blocks the Harvesting Plane never takes. */
	public static final TagKey<Block> DENIED = TagKey.create(Registry.BLOCK_REGISTRY,
			AppliedSynapse.id("harvest_denied"));
	/** Plants whose crop can grow on the block above them, such as rice: the plane looks further up. */
	static final TagKey<Block> BEARS_ABOVE = TagKey.create(Registry.BLOCK_REGISTRY, AppliedSynapse.id("harvest_above"));

	/** Asks the server, including protection mods, whether a player may take a block. */
	@FunctionalInterface
	public interface Permission {
		boolean mayHarvest(ServerLevel level, BlockPos pos, BlockState state, Player player);
	}

	public static Supplier<IPartItem<HarvestPlanePart>> plane;
	public static Supplier<Item> treeFellerModule;
	public static Supplier<Item> cropHarvesterModule;
	public static Supplier<Item> rangeCard;
	public static Supplier<Item> replantModule;
	public static Supplier<MenuType<HarvestPlaneMenu>> menu;
	public static Supplier<HarvestSettings> settings = () -> HarvestSettings.DEFAULT;
	public static Function<BlockState, @Nullable CropOverride> cropOverride = state -> null;
	public static Permission permission = (level, pos, state, player) -> true;

	private FarmingContent() {
	}
}
