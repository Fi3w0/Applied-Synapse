package com.fiw.synapse.ring;
import com.fiw.synapse.ring.terminal.RingTerminal;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;

import com.google.common.collect.MapMaker;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
import appeng.api.ids.AEComponents;
import appeng.api.inventories.InternalInventory;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableItem;
import appeng.api.upgrades.UpgradeInventories;
import appeng.core.definitions.AEItems;
import appeng.items.tools.powered.powersink.AEBasePoweredItem;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;

/**
 * The ME Ring: an AE2 battery item with card slots, linked to a network in a Wireless Access
 * Point. Function cards go into the card slots, one energy card into the battery slot, the ME HUD Card into its own.
 */
public final class MeRingItem extends AEBasePoweredItem implements IUpgradeableItem {
	public static final int CARD_SLOTS = 4;
	/** The slot after the card slots: it takes energy cards only, and they go nowhere else. */
	public static final int BATTERY_SLOT = CARD_SLOTS;
	/** After it, the place of the ME HUD Card, so that it takes no card slot. */
	public static final int HUD_SLOT = BATTERY_SLOT + 1;
	/** Then the place of the Signal Card. */
	public static final int SIGNAL_SLOT = HUD_SLOT + 1;
	public static final int ALL_SLOTS = SIGNAL_SLOT + 1;
	/**
	 * What is in the card slots of each ring in use. An update asks about 40 times and vanilla builds a
	 * stream for each. The contents never change (another card means new contents), and copies of a stack
	 * share them. Client and server threads both ask.
	 */
	private static final Map<ItemContainerContents, Set<Item>> CARD_KINDS = new MapMaker().weakKeys().makeMap();

	public MeRingItem(Properties properties) {
		super(() -> RingContent.settings.get().battery(), properties);
	}

	public static boolean isRing(ItemStack stack) {
		return stack.getItem() instanceof MeRingItem;
	}

	/**
	 * Puts a held ring into the empty ring slot when no ring is worn, so the ring screen opened
	 * with a ring in hand shows that ring.
	 */
	static void wearHeld(Player player) {
		if (Rings.worn(player) != null || !RingContent.slot.get(player).isEmpty()) {
			return;
		}
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack held = player.getItemInHand(hand);
			if (isRing(held)) {
				RingContent.slot.set(player, held.copy());
				player.setItemInHand(hand, ItemStack.EMPTY);
				return;
			}
		}
	}

	@Override
	public IUpgradeInventory getUpgrades(ItemStack stack) {
		IUpgradeInventory cards = UpgradeInventories.forItem(stack, ALL_SLOTS, MeRingItem::onCardsChanged);
		if (cards instanceof AppEngInternalInventory inventory) {
			inventory.setFilter(new SlotFilter(cards));
		}
		return cards;
	}

	/** AE2's own limit per card, and the right kind of card for the slot. */
	private record SlotFilter(IUpgradeInventory cards) implements IAEItemFilter {
		@Override
		public boolean allowInsert(InternalInventory inventory, int slot, ItemStack stack) {
			return fits(stack, slot)
					&& cards.getInstalledUpgrades(stack.getItem()) < cards.getMaxInstalled(stack.getItem());
		}
	}

	/** Whether this kind of card belongs in the slot. An older ring's HUD card may still sit, and work, in a card slot. */
	public static boolean fits(ItemStack card, int slot) {
		return switch (slot) {
			case BATTERY_SLOT -> isEnergyCard(card);
			case HUD_SLOT -> card.is(RingContent.card(RingCard.HUD));
			case SIGNAL_SLOT -> card.is(RingContent.signalCard.get());
			default -> !isEnergyCard(card) && !card.is(RingContent.card(RingCard.HUD))
					&& !card.is(RingContent.signalCard.get());
		};
	}

	public static boolean isEnergyCard(ItemStack stack) {
		return AEItems.ENERGY_CARD.is(stack) || stack.is(RingContent.denseEnergyCard.get())
				|| stack.is(RingContent.singularityEnergyCard.get()) || stack.is(RingContent.creativeEnergyCard.get());
	}

	private static void onCardsChanged(ItemStack stack, IUpgradeInventory cards) {
		int multiplier = RingContent.settings.get().batteryMultiplier(cards.getInstalledUpgrades(AEItems.ENERGY_CARD),
				cards.getInstalledUpgrades(RingContent.denseEnergyCard.get()),
				cards.getInstalledUpgrades(RingContent.singularityEnergyCard.get()));
		((MeRingItem) stack.getItem()).setAEMaxPowerMultiplier(stack, multiplier);
	}

	public static RingOptions options(ItemStack ring) {
		return ring.getOrDefault(RingContent.options.get(), RingOptions.DEFAULT);
	}

	public static void setOptions(ItemStack ring, RingOptions options) {
		ring.set(RingContent.options.get(), options);
	}

	public static List<Waypoint> waypoints(ItemStack ring) {
		return ring.getOrDefault(RingContent.waypoints.get(), List.of());
	}

	public static void setWaypoints(ItemStack ring, List<Waypoint> waypoints) {
		ring.set(RingContent.waypoints.get(), List.copyOf(waypoints));
	}

	/** Installed, switched on and not disabled by an admin toggle. */
	public static boolean active(ItemStack ring, RingCard card) {
		return FeatureToggleManager.isEnabled(FeatureId.ME_RING)
				&& FeatureToggleManager.isItemEnabled(RingContent.card(card))
				&& installed(ring, card) && options(ring).enabled(card);
	}

	public static boolean installed(ItemStack ring, RingCard card) {
		return isRing(ring) && hasCard(ring, RingContent.card(card));
	}

	/** Reads the installed cards from the stack's own data, without building an upgrade inventory. */
	private static boolean hasCard(ItemStack ring, Item card) {
		ItemContainerContents cards = ring.get(AEComponents.UPGRADES);
		return cards != null && CARD_KINDS.computeIfAbsent(cards, MeRingItem::kinds).contains(card);
	}

	/** The installed card itself, with what is set on it, or empty. */
	static ItemStack cardStack(ItemStack ring, RingCard card) {
		ItemContainerContents cards = ring.get(AEComponents.UPGRADES);
		return cards == null ? ItemStack.EMPTY : cards.nonEmptyItemCopyStream()
				.filter(stack -> stack.is(RingContent.card(card))).findFirst().orElse(ItemStack.EMPTY);
	}

	private static Set<Item> kinds(ItemContainerContents cards) {
		return cards.nonEmptyItemCopyStream().map(ItemStack::getItem).collect(Collectors.toUnmodifiableSet());
	}

	public static int activeCount(ItemStack ring) {
		int count = 0;
		for (RingCard card : RingCard.values()) {
			if (active(ring, card)) {
				count++;
			}
		}
		return count;
	}

	public static IUpgradeInventory cards(ItemStack ring) {
		return ((MeRingItem) ring.getItem()).getUpgrades(ring);
	}

	/** With a Creative Energy Card the ring never runs empty and needs no charging. */
	public static boolean creative(ItemStack ring) {
		return isRing(ring) && hasCard(ring, RingContent.creativeEnergyCard.get())
				&& FeatureToggleManager.isItemEnabled(RingContent.creativeEnergyCard.get());
	}

	/** With a Signal Card the ring reaches its network from any distance and dimension. */
	public static boolean signal(ItemStack ring) {
		return isRing(ring) && hasCard(ring, RingContent.signalCard.get())
				&& FeatureToggleManager.isItemEnabled(RingContent.signalCard.get());
	}

	/** Whether the battery holds at least {@code amount} AE, without draining it. */
	public static boolean canUse(ItemStack ring, double amount) {
		return ((MeRingItem) ring.getItem()).extractAEPower(ring, amount, Actionable.SIMULATE) >= amount;
	}

	/** Takes AE from the battery. Returns false, taking nothing, when the battery holds less. */
	public static boolean use(ItemStack ring, double amount) {
		if (!canUse(ring, amount)) {
			return false;
		}
		((MeRingItem) ring.getItem()).extractAEPower(ring, amount, Actionable.MODULATE);
		return true;
	}

	@Override
	public double getAECurrentPower(ItemStack stack) {
		return creative(stack) ? getAEMaxPower(stack) : super.getAECurrentPower(stack);
	}

	@Override
	public double extractAEPower(ItemStack stack, double amount, Actionable mode) {
		return creative(stack) ? amount : super.extractAEPower(stack, amount, mode);
	}

	@Override
	public double injectAEPower(ItemStack stack, double amount, Actionable mode) {
		return creative(stack) ? amount : super.injectAEPower(stack, amount, mode);
	}

	@Override
	public double getChargeRate(ItemStack stack) {
		// AE2's wireless terminal rate: 800 AE/t, plus 800 per battery multiple.
		return 800d * (1 + getAEMaxPower(stack) / RingContent.settings.get().battery());
	}

	/** Right-click puts the ring in the ring slot, swapping out the one worn there. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide()) {
			ItemStack held = player.getItemInHand(hand);
			ItemStack worn = RingContent.slot.get(player);
			RingContent.slot.set(player, held.copy());
			player.setItemInHand(hand, worn);
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 1, 1.4F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> lines, TooltipFlag flag) {
		if (creative(stack)) {
			lines.accept(Component.translatable("item.applied_synapse.me_ring.creative")
					.withStyle(ChatFormatting.LIGHT_PURPLE));
		} else {
			super.appendHoverText(stack, context, display, lines, flag);
		}
		boolean linked = stack.has(AEComponents.WIRELESS_LINK_TARGET);
		lines.accept(Component.translatable("item.applied_synapse.me_ring." + (linked ? "linked" : "unlinked"))
				.withStyle(linked ? ChatFormatting.GREEN : ChatFormatting.RED));
		lines.accept(Component.translatable("item.applied_synapse.me_ring.hint",
				Component.keybind("key.applied_synapse.open")).withStyle(ChatFormatting.GRAY));
		ItemStack terminal = RingTerminal.in(stack);
		if (!terminal.isEmpty()) {
			lines.accept(terminal.getHoverName().copy().withStyle(ChatFormatting.GRAY));
		}
		if (hasCard(stack, RingContent.signalCard.get())) {
			lines.accept(Component.translatable(RingContent.signalCard.get().getDescriptionId())
					.withStyle(ChatFormatting.GRAY));
		}
		for (RingCard card : RingCard.values()) {
			if (installed(stack, card)) {
				boolean on = options(stack).enabled(card);
				lines.accept(Component.translatable(RingContent.card(card).getDescriptionId())
						.withStyle(on ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
			}
		}
	}
}
