package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.grid;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.stored;

import java.util.Arrays;
import java.util.List;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.tooltip.StockKeeperTooltipProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.fiw.synapse.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;

/** A Stock Keeper told to craft, with ingredients, patterns or a CPU that do not fit at first sight. */
final class BreakStockTests {
	private static final BlockPos CPU = new BlockPos(3, 1, 1);
	private static final BlockPos PROVIDER = KEEPER.south();
	private static final RuleOptions CRAFT = RuleOptions.NONE.withCraft(true);

	/** A pattern that allows substitutes, encoded with oak: one oak and one spruce plank make the sticks. */
	static void usesSubstitutes(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = stickKeeper(helper);
		addSticks(helper, Items.OAK_PLANKS, true);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			insert(helper, keeper, Items.OAK_PLANKS, 1);
			insert(helper, keeper, Items.SPRUCE_PLANKS, 1);
			keepSticks(keeper, 4);
		}).thenWaitUntil(() -> check(helper, count(helper, keeper, Items.STICK) == 4, "no sticks"))
				.thenExecute(() -> check(helper, count(helper, keeper, Items.OAK_PLANKS) == 0
						&& count(helper, keeper, Items.SPRUCE_PLANKS) == 0, "planks left"))
				.thenSucceed();
	}

	/** Without substitutes the other planks stay. */
	static void leavesOtherItems(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = stickKeeper(helper);
		addSticks(helper, Items.OAK_PLANKS, false);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			insert(helper, keeper, Items.OAK_PLANKS, 1);
			insert(helper, keeper, Items.SPRUCE_PLANKS, 5);
			keepSticks(keeper, 4);
		}).thenIdle(60).thenExecute(() -> check(helper, count(helper, keeper, Items.STICK) == 0
				&& count(helper, keeper, Items.SPRUCE_PLANKS) == 5, "used planks the pattern does not allow"))
				.thenSucceed();
	}

	/** Two patterns for one item: whichever has its ingredients is used, not always the first. */
	static void usesThePatternThatCanRun(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = stickKeeper(helper);
		addSticks(helper, Items.OAK_PLANKS, false);
		addSticks(helper, Items.BAMBOO, false);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			insert(helper, keeper, Items.BAMBOO, 2);
			keepSticks(keeper, 1);
		}).thenWaitUntil(() -> check(helper, count(helper, keeper, Items.STICK) == 1, "no stick from bamboo"))
				.thenExecute(() -> {
					insert(helper, keeper, Items.OAK_PLANKS, 2);
					keeper.setRuleTarget(0, 5);
				})
				.thenWaitUntil(() -> check(helper, count(helper, keeper, Items.STICK) == 5, "no sticks from planks"))
				.thenSucceed();
	}

	/** 5,000 are missing and the only CPU holds about 1,000: it gets a job of its size, not none. */
	static void fitsTheJobToTheCpu(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		helper.setBlock(CPU, AEBlocks.CRAFTING_STORAGE_1K.block());
		helper.setBlock(PROVIDER, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(PROVIDER.above(), Blocks.CHEST);
		AEItemKey stone = AEItemKey.of(Items.STONE);
		patterns(helper).getLogic().getPatternInv().addItems(PatternDetailsHelper.encodeProcessingPattern(
				List.of(new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1)), List.of(new GenericStack(stone, 1))));
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			insert(helper, keeper, Items.COBBLESTONE, 5000);
			keeper.setRuleItem(0, stone);
			keeper.setRuleTarget(0, 5000);
			keeper.setRuleOptions(0, CRAFT);
		}).thenWaitUntil(() -> {
			keeper.runRules();
			check(helper, grid(helper, keeper).getCraftingService().getCpus().stream().anyMatch(ICraftingCPU::isBusy),
					"the CPU has no job");
		}).thenExecute(() -> {
			long asked = grid(helper, keeper).getCraftingService().getCpus().iterator().next().getJobStatus()
					.crafting().amount();
			check(helper, asked >= 200 && asked < 5000, "a job for " + asked);
		}).thenSucceed();
	}

	/** A map maker's item: hovering over its name shows an enchanted sword. The tooltip still names it. */
	static void namesThatShowAnItem(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
		sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 5);
		ItemStack token = new ItemStack(Items.PAPER);
		token.set(DataComponents.CUSTOM_NAME, Component.literal("Token").withStyle(style -> style
				.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(sword)))));
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			keeper.setRuleItem(0, AEItemKey.of(token));
			CompoundTag data = new CompoundTag();
			new StockKeeperTooltipProvider().provideServerData(helper.makeMockPlayer(GameType.SURVIVAL), keeper, data);
			var shown = ComponentSerialization.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,
				data.getList("sk_rules", CompoundTag.TAG_COMPOUND).getCompound(0).get("name")).result();
			check(helper, shown.isPresent() && shown.get().getString().equals("Token"), "tooltip " + data);
		}).thenSucceed();
	}

	private static StockKeeperBlockEntity stickKeeper(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		helper.setBlock(CPU, Blocks.AIR);
		helper.setBlock(PROVIDER, AEBlocks.PATTERN_PROVIDER.block());
		return keeper;
	}

	private static void keepSticks(StockKeeperBlockEntity keeper, int target) {
		keeper.setRuleItem(0, AEItemKey.of(Items.STICK));
		keeper.setRuleTarget(0, target);
		keeper.setRuleOptions(0, CRAFT);
	}

	/** Two of {@code from}, one above the other, make sticks. */
	private static void addSticks(GameTestHelper helper, Item from, boolean substitutes) {
		ItemStack[] slots = new ItemStack[9];
		Arrays.fill(slots, ItemStack.EMPTY);
		slots[0] = new ItemStack(from);
		slots[3] = new ItemStack(from);
		var level = helper.getLevel();
		var input = CraftingInput.of(3, 3, List.of(slots));
		var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
		patterns(helper).getLogic().getPatternInv().addItems(PatternDetailsHelper.encodeCraftingPattern(recipe, slots,
				recipe.value().assemble(input, helper.getLevel().registryAccess()), substitutes, false));
	}

	private static PatternProviderBlockEntity patterns(GameTestHelper helper) {
		return PatternProviderBlockEntity.class.cast(helper.getBlockEntity(PROVIDER));
	}

	private static long count(GameTestHelper helper, StockKeeperBlockEntity keeper, Item item) {
		return stored(helper, keeper, AEItemKey.of(item));
	}

	static void insert(GameTestHelper helper, StockKeeperBlockEntity keeper, Item item, long amount) {
		long done = grid(helper, keeper).getStorageService().getInventory().insert(AEItemKey.of(item), amount,
				Actionable.MODULATE, IActionSource.empty());
		check(helper, done == amount, "inserted " + done + " " + item);
	}

	private BreakStockTests() {
	}
}
