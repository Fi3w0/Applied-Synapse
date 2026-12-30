package com.fiw.synapse.tooltip;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.CountFormat;
import com.fiw.synapse.core.UnitAmount;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.ring.Rings;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.player.Player;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;

/** Shared helpers for Applied Synapse's AE2 igtooltip (Jade/WTHIT) providers. */
public final class TooltipFormat {
	static final String KEY = "tooltip.applied_synapse.";
	private static final String TAG_RING = "synapse_ring";

	private TooltipFormat() {
	}

	/** True when the player is wearing an ME Ring and the feature is enabled (unlocks extra readout lines). */
	private static boolean wearingRing(Player player) {
		return player != null && FeatureToggleManager.isEnabled(FeatureId.ME_RING) && Rings.worn(player) != null;
	}

	/** Tells the client whether to show the extra lines, and returns the same. */
	static boolean putRing(CompoundTag data, Player player) {
		boolean ring = wearingRing(player);
		data.putBoolean(TAG_RING, ring);
		return ring;
	}

	/** What {@link #putRing} said. */
	static boolean hasRing(CompoundTag data) {
		return data.getBoolean(TAG_RING);
	}

	/**
	 * Sends a name as a component, not as text: the server only knows English, so the player's own
	 * game has to translate it. Only a name that needs the registries, for one because hovering over
	 * it shows an enchanted item, is sent as its text.
	 */
	static void putName(CompoundTag data, String tag, Component name) {
		data.put(tag, ComponentSerialization.CODEC.encodeStart(NbtOps.INSTANCE, name).result()
				.orElseGet(() -> StringTag.valueOf(name.getString())));
	}

	/** The name as it can stand inside a line for {@link #putName}: as text where it needs the registries. */
	public static Component sendable(Component name) {
		return ComponentSerialization.CODEC.encodeStart(NbtOps.INSTANCE, name).isSuccess() ? name
				: Component.literal(name.getString());
	}

	static Component name(CompoundTag data, String tag) {
		return data.contains(tag) ? ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, data.get(tag)).result()
				.orElse(Component.empty()) : Component.empty();
	}

	/** Formats an item count or fluid amount (from one bucket up as "B", less as "mB"). */
	public static String amount(AEKey key, long amount) {
		return amount(key instanceof AEFluidKey, amount);
	}

	static String amount(boolean fluid, long amount) {
		if (!fluid) {
			return CountFormat.compact(amount);
		}
		if (amount < AEFluidKey.AMOUNT_BUCKET) {
			return amount + " mB";
		}
		long buckets = amount / AEFluidKey.AMOUNT_BUCKET;
		return (buckets < 1000 ? UnitAmount.show(amount, AEFluidKey.AMOUNT_BUCKET) : CountFormat.compact(buckets)) + " B";
	}
}
