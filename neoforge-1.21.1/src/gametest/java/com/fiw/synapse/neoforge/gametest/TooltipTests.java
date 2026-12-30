package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.tooltip.HarvestPlaneTooltipProvider;
import com.fiw.synapse.tooltip.HoloTerminalTooltipProvider;
import com.fiw.synapse.tooltip.RuleBusTooltipProvider;
import com.fiw.synapse.tooltip.SecurityStationTooltipProvider;
import com.fiw.synapse.tooltip.StockKeeperTooltipProvider;
import com.fiw.synapse.tooltip.SynapseTooltipProvider;

import net.minecraft.locale.Language;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.integrations.igtooltip.CommonRegistration;
import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.TooltipProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** AE2 igtooltip (Jade/WTHIT) providers: ServiceLoader discovery, Stock Keeper, Rule buses, ring detail. */
final class TooltipTests {
	/** ServiceLoader finds SynapseTooltipProvider, and Stock Keeper shows 3 rules normally vs all with ME Ring. */
	static void stockKeeperTooltipAndRingDetail(GameTestHelper helper) {
		boolean discovered = ServiceLoader.load(TooltipProvider.class, TooltipProvider.class.getClassLoader())
				.stream().anyMatch(p -> p.type() == SynapseTooltipProvider.class);
		check(helper, discovered, "SynapseTooltipProvider not found via ServiceLoader");

		StockKeeperBlockEntity keeper = buildNetwork(helper);
		StockKeeperTooltipProvider provider = new StockKeeperTooltipProvider();
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					Player player = helper.makeMockPlayer(GameType.SURVIVAL);
					// Negative: empty Stock Keeper shows "empty" line and no rule lines.
					List<String> emptyLines = render(provider, player, keeper);
					check(helper, emptyLines.stream().anyMatch(s -> s.contains("empty") || s.contains("No rules")),
							"empty keeper tooltip: " + emptyLines);

					keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(500).withCraft(true));
					keeper.setRuleItem(1, AEItemKey.of(Items.GOLD_INGOT));
					keeper.setRuleItem(2, AEItemKey.of(Items.DIAMOND));
					keeper.setRuleKey(3, AEFluidKey.of(Fluids.WATER));
					keeper.setRuleTarget(3, 12);

					// Without ring: capped at 3 rules + "more" line, no cap/craft flags.
					List<String> basic = render(provider, player, keeper);
					check(helper, basic.size() == 4, "expected 3 rules + more line, got: " + basic);
					check(helper, basic.stream().noneMatch(TooltipTests::showsCap), "ring detail leaked: " + basic);

					// With ME Ring worn: shows all 4 rules (including Water in B) + cap/craft flags.
					RingContent.slot.set(player, new ItemStack(RingContent.ring.get()));
					List<String> rich = render(provider, player, keeper);
					check(helper, rich.size() == 4, "expected 4 rules with ring, got: " + rich);
					check(helper, rich.stream().anyMatch(s -> showsCap(s) && s.contains("craft")),
							"missing ring flags: " + rich);
					check(helper, rich.stream().anyMatch(s -> s.contains("12 B")), "missing fluid B rule: " + rich);
				})
				.thenSucceed();
	}

	/** Every card of the ring and the plane says what it does, with a text that exists. */
	static void cardsSayWhatTheyDo(GameTestHelper helper) {
		List<Item> cards = new ArrayList<>(List.of(RingContent.denseEnergyCard.get(),
				RingContent.singularityEnergyCard.get(),
				RingContent.creativeEnergyCard.get(), FarmingContent.treeFellerModule.get(),
				FarmingContent.cropHarvesterModule.get(), FarmingContent.replantModule.get(),
				FarmingContent.rangeCard.get()));
		RingContent.cards.values().forEach(card -> cards.add(card.get()));
		for (Item card : cards) {
			String key = card.getDescriptionId() + ".tooltip";
			check(helper, Language.getInstance().has(key), "no text for " + key);
			check(helper, hover(helper, new ItemStack(card)).contains(key), card + " does not show " + key);
		}
		check(helper, hover(helper, new ItemStack(RingContent.ring.get())).contains("item.applied_synapse.me_ring.hint"),
				"the ring does not say how to wear it");
		helper.succeed();
	}

	private static List<String> hover(GameTestHelper helper, ItemStack stack) {
		return stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL).stream()
				.map(Component::getContents).filter(TranslatableContents.class::isInstance)
				.map(contents -> ((TranslatableContents) contents).getKey()).toList();
	}

	/** Rule Import Bus reports idle without filter, last moved after moving, and stuck when holding back. */
	static void ruleBusTooltipStates(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		RuleBusTooltipProvider.IoBus provider = new RuleBusTooltipProvider.IoBus();
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					Player player = helper.makeMockPlayer(GameType.SURVIVAL);
					// Negative: no filter installed -> idle_no_filter.
					List<String> noFilter = render(provider, player, bus);
					check(helper, noFilter.stream().anyMatch(s -> s.contains("no_filter") || s.contains("Rule Filter")),
							"missing no-filter line: " + noFilter);

					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 16));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.TAG, "#c:ingots", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(4));
				})
				.thenWaitUntil(() -> check(helper, bus.lastMovedKey() != null, "bus never moved iron"))
				.thenExecute(() -> {
					Player player = helper.makeMockPlayer(GameType.SURVIVAL);
					RingContent.slot.set(player, new ItemStack(RingContent.ring.get()));
					List<String> moved = render(provider, player, bus);
					check(helper, moved.stream().anyMatch(s -> s.contains("last_moved") || s.contains("Last moved")),
							"missing last-moved line: " + moved);
					check(helper, moved.stream().anyMatch(s -> s.contains("regulator") || s.contains("Regulator")),
							"missing ring regulator line: " + moved);

					// Holding back -> stuck line takes precedence.
					bus.holdBack(AEItemKey.of(Items.GOLD_INGOT), 5);
					List<String> stuck = render(provider, player, bus);
					check(helper, stuck.stream().anyMatch(s -> s.contains("stuck_holding") || s.contains("Stuck")),
							"missing stuck line: " + stuck);
				})
				.thenSucceed();
	}

	/** Negative security check: Security Station tooltip does not leak trusted count to strangers. */
	static void securityStationTooltipRespectsTrust(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, SecurityContent.block.get());
		SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(pos));
		Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
		Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
		station.placedBy(owner);
		RingContent.slot.set(owner, new ItemStack(RingContent.ring.get()));
		RingContent.slot.set(stranger, new ItemStack(RingContent.ring.get()));

		SecurityStationTooltipProvider provider = new SecurityStationTooltipProvider();
		List<String> strangerLines = render(provider, stranger, station);
		List<String> ownerLines = render(provider, owner, station);
		check(helper, strangerLines.stream().noneMatch(s -> s.contains("trusted") || s.contains("Trusted")),
				"stranger saw trusted count: " + strangerLines);
		check(helper, ownerLines.stream().anyMatch(s -> s.contains("trusted") || s.contains("Trusted")),
				"owner did not see trusted count: " + ownerLines);
		helper.succeed();
	}

	/** Names reach the client as translatable components: the server only has English to offer. */
	static void namesAreTranslatedByTheClient(GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 1, 1), StockContent.block.get());
		var keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)));
		keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
		CompoundTag data = new CompoundTag();
		new StockKeeperTooltipProvider().provideServerData(helper.makeMockPlayer(GameType.SURVIVAL), keeper, data);
		Component name = ComponentSerialization.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,
				data.getList("sk_rules", CompoundTag.TAG_COMPOUND).getCompound(0).get("name")).result().orElse(Component.empty());
		check(helper, name.getContents() instanceof TranslatableContents, "the name was sent as text: " + name);
		helper.succeed();
	}

	/** Harvesting Plane reports Replant Module only when paired with Crop Harvester. */
	static void harvestPlaneTooltipShowsReplant(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		HarvestPlanePart plane = (HarvestPlanePart) PartHelper.setPart(helper.getLevel(), pos, Direction.UP, null,
				FarmingContent.plane.get());
		HarvestPlaneTooltipProvider provider = new HarvestPlaneTooltipProvider();
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);

		// Replant Module alone without Crop Harvester does not report active replanting.
		plane.getUpgrades().addItems(new ItemStack(FarmingContent.replantModule.get()));
		List<String> replantAlone = render(provider, player, plane);
		check(helper, replantAlone.stream().noneMatch(s -> s.contains("Replant") || s.contains("replant")),
				"replant shown without crop harvester: " + replantAlone);

		// Crop Harvester alone does not report replanting.
		plane.getUpgrades().clear();
		plane.getUpgrades().addItems(new ItemStack(FarmingContent.cropHarvesterModule.get()));
		List<String> cropOnly = render(provider, player, plane);
		check(helper, cropOnly.stream().noneMatch(s -> s.contains("Replant") || s.contains("replant")),
				"replant shown without replant module: " + cropOnly);

		// Both installed -> replanting line appears.
		plane.getUpgrades().addItems(new ItemStack(FarmingContent.replantModule.get()));
		List<String> both = render(provider, player, plane);
		check(helper, both.stream().anyMatch(s -> s.contains("Replant") || s.contains("replant")),
				"missing replant line on plane tooltip: " + both);
		helper.succeed();
	}

	/** Holo Terminal tooltip is registered, hides types from strangers and reports lockdown. */
	static void holoTerminalTooltipAndPrivacy(GameTestHelper helper) {
		List<Class<?>> registered = new ArrayList<>();
		new SynapseTooltipProvider().registerCommon(new CommonRegistration() {
			@Override
			public <T extends net.minecraft.world.level.block.entity.BlockEntity> void addBlockEntityData(
					ResourceLocation id, Class<T> blockEntityClass, ServerDataProvider<? super T> provider) {
				registered.add(blockEntityClass);
				// Jade lists every provider by this name in its settings.
				String name = "config.jade.plugin_" + id.getNamespace() + "." + id.getPath();
				check(helper, Language.getInstance().has(name), "no translation for " + name);
			}
		});
		check(helper, registered.contains(HoloTerminalBlockEntity.class),
				"HoloTerminalBlockEntity not registered in SynapseTooltipProvider");

		BlockPos cell = new BlockPos(0, 1, 1);
		BlockPos drivePos = new BlockPos(1, 1, 1);
		BlockPos holoPos = new BlockPos(2, 1, 1);
		BlockPos stationPos = new BlockPos(3, 1, 1);
		ServerPlayer owner = SecurityNetwork.player(helper, "HoloTipOwner");
		ServerPlayer stranger = SecurityNetwork.player(helper, "HoloTipStranger");

		helper.setBlock(cell, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(drivePos, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(holoPos, HoloContent.block.get());
		helper.setBlock(stationPos, SecurityContent.block.get());
		SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(stationPos));
		station.placedBy(owner);

		HoloTerminalTooltipProvider provider = new HoloTerminalTooltipProvider();
		helper.startSequence()
				.thenIdle(45)
				.thenExecute(() -> {
					HoloTerminalBlockEntity terminal = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holoPos));
					var storage = terminal.node().getGrid().getStorageService().getInventory();
					storage.insert(AEItemKey.of(Items.IRON_INGOT), 32, Actionable.MODULATE, IActionSource.empty());
				})
				.thenIdle(25)
				.thenExecute(() -> {
					HoloTerminalBlockEntity terminal = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holoPos));
					List<String> ownerLines = render(provider, owner, terminal);
					check(helper, ownerLines.stream().anyMatch(s -> s.contains("1")),
							"owner did not see stored types: " + ownerLines);
					List<String> strangerLines = render(provider, stranger, terminal);
					check(helper, strangerLines.isEmpty(),
							"stranger saw guarded Holo Terminal details: " + strangerLines);
					station.setLockdown(true);
				})
				.thenIdle(25)
				.thenExecute(() -> {
					HoloTerminalBlockEntity terminal = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holoPos));
					List<String> lockedLines = render(provider, owner, terminal);
					check(helper, lockedLines.stream().anyMatch(s -> s.contains("lockdown") || s.contains("Locked")),
							"lockdown not shown on Holo Terminal tooltip: " + lockedLines);
					check(helper, lockedLines.stream().noneMatch(s -> s.contains("1")),
							"stored types leaked during lockdown: " + lockedLines);
				})
				.thenSucceed();
	}

	/** The maximum of a rule, by its English text or its key: a server may not have the mod's texts. */
	private static boolean showsCap(String line) {
		return line.contains("at most 500") || line.contains("detail.cap");
	}

	static <T> List<String> render(
			appeng.api.integrations.igtooltip.providers.ServerDataProvider<T> server,
			Player player, T target) {
		@SuppressWarnings("unchecked")
		var body = (appeng.api.integrations.igtooltip.providers.BodyProvider<T>) server;
		CompoundTag data = new CompoundTag();
		server.provideServerData(player, target, data);
		List<String> lines = new ArrayList<>();
		TooltipBuilder builder = new TooltipBuilder() {
			@Override
			public void addLine(Component line) {
				lines.add(line.getString());
			}

			@Override
			public void addLine(Component line, ResourceLocation id) {
				lines.add(line.getString());
			}
		};
		body.buildTooltip(target, new TooltipContext(data, Vec3.ZERO, player), builder);
		return lines;
	}

	private TooltipTests() {
	}
}
