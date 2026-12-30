package com.fiw.synapse.ring;

import com.fiw.synapse.ring.terminal.RingTerminal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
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
	public static final int BATTERY_SLOT = CARD_SLOTS;
	public static final int HUD_SLOT = BATTERY_SLOT + 1;
	/** Then the place of the Signal Card. */
	public static final int SIGNAL_SLOT = HUD_SLOT + 1;
	public static final int ALL_SLOTS = SIGNAL_SLOT + 1;

	public MeRingItem(Properties properties) {
		super(() -> RingContent.settings.get().battery(), properties);
	}

	public static boolean isRing(ItemStack stack) {
		return stack.getItem() instanceof MeRingItem;
	}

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

	private record SlotFilter(IUpgradeInventory cards) implements IAEItemFilter {
		@Override
		public boolean allowInsert(InternalInventory inventory, int slot, ItemStack stack) {
			return fits(stack, slot)
					&& cards.getInstalledUpgrades(stack.getItem()) < cards.getMaxInstalled(stack.getItem());
		}
	}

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
		return AEItems.ENERGY_CARD.isSameAs(stack) || stack.is(RingContent.denseEnergyCard.get())
				|| stack.is(RingContent.singularityEnergyCard.get()) || stack.is(RingContent.creativeEnergyCard.get());
	}

	private static void onCardsChanged(ItemStack stack, IUpgradeInventory cards) {
		int multiplier = RingContent.settings.get().batteryMultiplier(cards.getInstalledUpgrades(AEItems.ENERGY_CARD),
				cards.getInstalledUpgrades(RingContent.denseEnergyCard.get()),
				cards.getInstalledUpgrades(RingContent.singularityEnergyCard.get()));
		((MeRingItem) stack.getItem()).setAEMaxPowerMultiplier(stack, multiplier);
	}

	public static RingOptions options(ItemStack ring) {
		return RingContent.options.getOrDefault(ring, RingOptions.DEFAULT);
	}

	public static void setOptions(ItemStack ring, RingOptions options) {
		RingContent.options.set(ring, options);
	}

	public static List<Waypoint> waypoints(ItemStack ring) {
		return RingContent.waypoints.getOrDefault(ring, List.of());
	}

	public static void setWaypoints(ItemStack ring, List<Waypoint> waypoints) {
		RingContent.waypoints.set(ring, List.copyOf(waypoints));
	}

	public static boolean active(ItemStack ring, RingCard card) {
		return FeatureToggleManager.isEnabled(FeatureId.ME_RING)
				&& FeatureToggleManager.isItemEnabled(RingContent.card(card))
				&& installed(ring, card) && options(ring).enabled(card);
	}

	public static boolean installed(ItemStack ring, RingCard card) {
		return isRing(ring) && hasCard(ring, RingContent.card(card));
	}

	/** The ids as they are saved, kept because a look asks for each card many times. */
	private static final Map<Item, String> CARD_IDS = new ConcurrentHashMap<>();

	/** Reads the installed cards from AE2's upgrades NBT list without building an inventory. */
	private static boolean hasCard(ItemStack ring, Item card) {
		CompoundTag root = ring.getTag();
		if (root == null || !root.contains("upgrades", Tag.TAG_LIST)) {
			return false;
		}
		var upgrades = root.getList("upgrades", Tag.TAG_COMPOUND);
		String wantedStr = CARD_IDS.computeIfAbsent(card, item -> BuiltInRegistries.ITEM.getKey(item).toString());
		for (int i = 0; i < upgrades.size(); i++) {
			CompoundTag itemTag = upgrades.getCompound(i);
			if (wantedStr.equals(itemTag.getString("id")) && itemTag.getByte("Count") > 0) {
				return true;
			}
		}
		return false;
	}

	/** The installed card itself, with what is set on it, or empty. */
	static ItemStack cardStack(ItemStack ring, RingCard card) {
		CompoundTag root = ring.getTag();
		if (root != null) {
			String wanted = BuiltInRegistries.ITEM.getKey(RingContent.card(card)).toString();
			for (Tag saved : root.getList("upgrades", Tag.TAG_COMPOUND)) {
				if (saved instanceof CompoundTag item && wanted.equals(item.getString("id"))) {
					return ItemStack.of(item);
				}
			}
		}
		return ItemStack.EMPTY;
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

	public static boolean creative(ItemStack ring) {
		return isRing(ring) && hasCard(ring, RingContent.creativeEnergyCard.get())
				&& FeatureToggleManager.isItemEnabled(RingContent.creativeEnergyCard.get());
	}

	/** With a Signal Card the ring reaches its network from any distance and dimension. */
	public static boolean signal(ItemStack ring) {
		return isRing(ring) && hasCard(ring, RingContent.signalCard.get())
				&& FeatureToggleManager.isItemEnabled(RingContent.signalCard.get());
	}

	public static boolean canUse(ItemStack ring, double amount) {
		return ((MeRingItem) ring.getItem()).extractAEPower(ring, amount, Actionable.SIMULATE) >= amount;
	}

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
		return 800d * (1 + getAEMaxPower(stack) / RingContent.settings.get().battery());
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide()) {
			ItemStack held = player.getItemInHand(hand);
			ItemStack worn = RingContent.slot.get(player);
			RingContent.slot.set(player, held.copy());
			player.setItemInHand(hand, worn);
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ARMOR_EQUIP_GENERIC, SoundSource.PLAYERS, 1, 1.4F);
		}
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
		if (creative(stack)) {
			lines.add(Component.translatable("item.applied_synapse.me_ring.creative")
					.withStyle(ChatFormatting.LIGHT_PURPLE));
		} else {
			super.appendHoverText(stack, level, lines, flag);
		}
		boolean linked = RingLink.target(stack) != null;
		lines.add(Component.translatable("item.applied_synapse.me_ring." + (linked ? "linked" : "unlinked"))
				.withStyle(linked ? ChatFormatting.GREEN : ChatFormatting.RED));
		lines.add(Component.translatable("item.applied_synapse.me_ring.hint",
				Component.keybind("key.applied_synapse.open")).withStyle(ChatFormatting.GRAY));
		ItemStack terminal = RingTerminal.in(stack);
		if (!terminal.isEmpty()) {
			lines.add(terminal.getHoverName().copy().withStyle(ChatFormatting.GRAY));
		}
		if (hasCard(stack, RingContent.signalCard.get())) {
			lines.add(Component.translatable(RingContent.signalCard.get().getDescriptionId())
					.withStyle(ChatFormatting.GRAY));
		}
		for (RingCard card : RingCard.values()) {
			if (installed(stack, card)) {
				boolean on = options(stack).enabled(card);
				lines.add(Component.translatable(RingContent.card(card).getDescriptionId())
						.withStyle(on ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
			}
		}
	}
}
