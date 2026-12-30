package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.card;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.me.storage.NetworkStorage;

/** Hardening round 18: items that must survive a blast, a creative break, a refused export and a dead wearer. */
final class HardeningItemLossTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);

	/** A creeper or a bed destroys some of the blocks it breaks, but never a keeper with items inside. */
	static void keeperKeepsContentsInABlast(GameTestHelper helper) {
		BlockPos centre = new BlockPos(3, 4, 3);
		for (Direction side : Direction.values()) {
			filledKeeper(helper, centre.relative(side));
		}
		Vec3 at = Vec3.atCenterOf(helper.absolutePos(centre));
		helper.getLevel().explode(null, at.x, at.y, at.z, 6, Level.ExplosionInteraction.BLOCK);
		int broken = 0;
		long kept = 0;
		for (Direction side : Direction.values()) {
			if (helper.getBlockState(centre.relative(side)).is(StockContent.block.get())) {
				kept += StockKeeperBlockEntity.class.cast(helper.getBlockEntity(centre.relative(side))).store().count(IRON);
			} else {
				broken++;
			}
		}
		check(helper, broken >= 5, "the blast only broke " + broken + " keepers");
		kept += droppedIron(helper, centre);
		check(helper, kept == 240, "iron left after the blast: " + kept + " of 240");
		helper.succeed();
	}

	/** Creative players get no drops, but the stored items still come out once, also with a wrench. */
	static void keeperDropsWhenBrokenInCreative(GameTestHelper helper) {
		BlockPos pos = new BlockPos(2, 1, 2);
		ServerPlayer player = SecurityNetwork.player(helper, "creative_break");
		player.setGameMode(GameType.CREATIVE);
		check(helper, player.isCreative(), "the player is not in creative");
		player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos.south(2))));

		helper.setBlock(pos, StockContent.block.get());
		player.gameMode.destroyBlock(helper.absolutePos(pos));
		check(helper, helper.getBlockState(pos).isAir(), "the empty keeper is still there");
		check(helper, helper.getEntities(EntityType.ITEM, pos, 3).isEmpty(), "an empty keeper dropped an item");

		filledKeeper(helper, pos);
		WrenchTests.click(helper, player, pos, true);
		check(helper, helper.getBlockState(pos).isAir(), "the wrench left the keeper");
		long inHand = player.getInventory().items.stream()
				.mapToLong(HardeningItemLossTests::ironIn).sum();
		long total = inHand + droppedIron(helper, pos);
		check(helper, total == 40, "the wrench gave back " + total + " of 40");

		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		filledKeeper(helper, pos);
		player.gameMode.destroyBlock(helper.absolutePos(pos));
		check(helper, helper.getBlockState(pos).isAir(), "the filled keeper is still there");
		long dropped = droppedIron(helper, pos);
		check(helper, dropped == 40, "a creative break gave back " + dropped + " of 40");
		helper.succeed();
	}

	/**
	 * Over the maximum, with no neighbour and only a storage that gives but takes nothing back (a
	 * machine output): the surplus stays where it is instead of piling up in the keeper.
	 */
	static void keeperLeavesWhatNobodyTakes(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		OneWayStorage output = new OneWayStorage(300);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			mountOnly(helper, keeper, output);
			keeper.setRuleItem(0, COBBLE);
			keeper.setRuleTarget(0, 0);
			keeper.setRuleOptions(0, RuleOptions.NONE.withMax(50));
			keeper.runRules();
			check(helper, output.held == 300 && keeper.store().isEmpty(),
					"output " + output.held + ", keeper " + keeper.store().entries());
			// With a neighbour that has room for one stack, exactly that stack leaves.
			nearlyFullChest(helper, KEEPER.above());
			keeper.runRules();
			check(helper, output.held == 236 && keeper.store().isEmpty(),
					"with a chest: output " + output.held + ", keeper " + keeper.store().entries());
			check(helper, chest(helper, KEEPER.above()).countItem(Items.COBBLESTONE) == 64, "the chest got the wrong count");
		}).thenSucceed();
	}

	/** The keeper's own crafter gives back what a recipe leaves over: three empty buckets from a cake. */
	static void keeperGivesBucketsBack(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
		BlockPos provider = KEEPER.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		ItemStack[] grid = List.of(Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG,
				Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT).stream().map(ItemStack::new).toArray(ItemStack[]::new);
		var level = helper.getLevel();
		var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, List.of(grid)), level)
				.orElseThrow();
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(provider)).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeCraftingPattern(recipe, grid, new ItemStack(Items.CAKE), false, false));
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			MEStorage network = StockKeeperTests.grid(helper, keeper).getStorageService().getInventory();
			for (ItemStack stack : grid) {
				network.insert(AEItemKey.of(stack), 1, Actionable.MODULATE, IActionSource.empty());
			}
			keeper.setRuleItem(0, AEItemKey.of(Items.CAKE));
			keeper.setRuleTarget(0, 1);
			keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true));
			keeper.runRules();
			check(helper, keeper.crafterBusy(), "did not start");
		}).thenWaitUntil(() -> check(helper, !keeper.crafterBusy()
				&& StockKeeperTests.stored(helper, keeper, AEItemKey.of(Items.CAKE)) == 1, "no cake"))
				.thenExecute(() -> {
					long empty = StockKeeperTests.stored(helper, keeper, AEItemKey.of(Items.BUCKET));
					long milk = StockKeeperTests.stored(helper, keeper, AEItemKey.of(Items.MILK_BUCKET));
					check(helper, empty == 3 && milk == 0, "buckets " + empty + ", milk " + milk);
				}).thenSucceed();
	}

	/** With keepInventory a dead player still wears the ring. It must not use up the network's food. */
	static void ringTakesNothingForTheDead(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.BREAD, 10);
			rig.insert(Items.TOTEM_OF_UNDYING, 2);
		}).thenIdle(3).thenExecute(() -> {
			ItemStack ring = rig.ring(card(RingCard.AUTO_FEED), card(RingCard.TOTEM_BACKUP));
			Player dead = rig.wearer(ring.copy());
			dead.setHealth(0);
			expectNothingTaken(helper, rig, dead, "dead player");
			Player ghost = helper.makeMockPlayer(GameType.SPECTATOR);
			ghost.setPos(dead.position());
			RingContent.slot.set(ghost, ring.copy());
			expectNothingTaken(helper, rig, ghost, "spectator");
		}).thenSucceed();
	}

	private static void expectNothingTaken(GameTestHelper helper, RingRig rig, Player player, String who) {
		player.getFoodData().setFoodLevel(6);
		RingService.update(player);
		RingService.totemUsed(player, InteractionHand.OFF_HAND);
		RingService.tick(player);
		check(helper, rig.stored(Items.BREAD) == 10, "fed a " + who);
		check(helper, rig.stored(Items.TOTEM_OF_UNDYING) == 2, "gave a totem to a " + who);
	}

	/** An item can have food points and no way to eat it: Auto-feed must not use it up. */
	static void ringSkipsFoodNobodyCanEat(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ItemStack odd = new ItemStack(OddItems.uneatable);
		odd.set(DataComponents.FOOD, new FoodProperties(6, 1, false, 1.6F, java.util.Optional.empty(), java.util.List.of()));
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(AEItemKey.of(odd), 4);
			rig.insert(Items.BREAD, 10);
		}).thenIdle(3).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(card(RingCard.AUTO_FEED)));
			player.getFoodData().setFoodLevel(14);
			RingService.update(player);
			check(helper, rig.stored(AEItemKey.of(odd)) == 4, "the uneatable food was used up");
			check(helper, player.getFoodData().getFoodLevel() == 19 && rig.stored(Items.BREAD) == 9,
					"food " + player.getFoodData().getFoodLevel() + ", bread " + rig.stored(Items.BREAD));
		}).thenSucceed();
	}

	/** A keeper holding 40 iron, as placed from an item. */
	private static void filledKeeper(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, StockContent.block.get());
		ItemStack filled = new ItemStack(StockContent.block.get());
		filled.set(StockContent.storedContents.get(), new StoredContents(List.of(new StoredContents.Entry(IRON, 40))));
		StockKeeperBlockEntity.class.cast(helper.getBlockEntity(pos)).applyComponentsFromItemStack(filled);
	}

	private static long droppedIron(GameTestHelper helper, BlockPos around) {
		return helper.getEntities(EntityType.ITEM, around, 12).stream().mapToLong(item -> ironIn(item.getItem())).sum();
	}

	private static long ironIn(ItemStack stack) {
		StoredContents contents = stack.get(StockContent.storedContents.get());
		return contents == null ? 0 : stack.getCount() * contents.entries().stream()
				.filter(entry -> entry.key().equals(IRON)).mapToLong(StoredContents.Entry::amount).sum();
	}

	/** Takes the drive's cell out, so that only {@code storage} is on the network. */
	private static void mountOnly(GameTestHelper helper, StockKeeperBlockEntity keeper, MEStorage storage) {
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1))).getInternalInventory()
				.setItemDirect(0, ItemStack.EMPTY);
		((NetworkStorage) StockKeeperTests.grid(helper, keeper).getStorageService().getInventory()).mount(10, storage);
	}

	private static Container chest(GameTestHelper helper, BlockPos pos) {
		return BaseContainerBlockEntity.class.cast(helper.getBlockEntity(pos));
	}

	/** A chest with room for one stack. */
	private static void nearlyFullChest(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, Blocks.CHEST);
		for (int slot = 1; slot < 27; slot++) {
			chest(helper, pos).setItem(slot, new ItemStack(Items.STICK, 64));
		}
	}

	/** Cobblestone that can be taken but not put back. */
	private static final class OneWayStorage implements MEStorage {
		private long held;

		private OneWayStorage(long held) {
			this.held = held;
		}

		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			long taken = COBBLE.equals(what) ? Math.min(amount, held) : 0;
			if (mode == Actionable.MODULATE) {
				held -= taken;
			}
			return taken;
		}

		@Override
		public void getAvailableStacks(KeyCounter out) {
			if (held > 0) {
				out.add(COBBLE, held);
			}
		}

		@Override
		public Component getDescription() {
			return Component.literal("one-way");
		}
	}

	private HardeningItemLossTests() {
	}
}
