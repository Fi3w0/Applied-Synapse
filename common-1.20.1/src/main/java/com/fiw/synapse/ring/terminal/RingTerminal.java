package com.fiw.synapse.ring.terminal;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.Rings;
import com.fiw.synapse.ring.WornStack;
import com.google.common.collect.MapMaker;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import appeng.items.tools.powered.WirelessTerminalItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The wireless terminal inside a ring. It is saved on the ring, but AE2's terminals change their stack in
 * place (battery, settings, crafting grid). So each player who uses one has a live stack, and
 * {@link #settle} writes it back to the ring before anything else looks at the ring.
 */
public final class RingTerminal {
	private static final String KEY = AppliedSynapse.MOD_ID + ":ring_terminal";
	/** Where AE2 writes the link, on the ring as on a terminal. */
	private static final String LINK = "accessPoint";
	/** By the player object, not its id: in single player the client's and the server's share one. */
	private static final Map<Player, Live> LIVE = new MapMaker().weakKeys().makeMap();

	private static final class Live {
		/** What the ring held when the stack was last read or written. */
		private CompoundTag contents;
		private final ItemStack stack;
		private ItemStack saved;

		Live(CompoundTag contents) {
			this.contents = contents.copy();
			this.stack = read(contents);
			this.saved = stack.copy();
		}
	}

	private RingTerminal() {
	}

	/** AE2's wireless terminals, and those of add-ons, which are built on them. */
	public static boolean fits(ItemStack stack) {
		return stack.getItem() instanceof WirelessTerminalItem;
	}

	@Nullable
	private static CompoundTag contents(ItemStack ring) {
		CompoundTag tag = ring.getTag();
		return tag != null && tag.contains(KEY, Tag.TAG_COMPOUND) ? tag.getCompound(KEY) : null;
	}

	/** A stack keeps the tag it is read from, so it gets its own: else changing it changes the ring. */
	private static ItemStack read(CompoundTag contents) {
		return ItemStack.of(contents.copy());
	}

	/** A copy of the terminal in this ring, or empty. */
	public static ItemStack in(ItemStack ring) {
		CompoundTag contents = contents(ring);
		return contents == null ? ItemStack.EMPTY : read(contents);
	}

	public static void put(ItemStack ring, ItemStack terminal) {
		if (terminal.isEmpty()) {
			ring.removeTagKey(KEY);
		} else {
			ring.getOrCreateTag().put(KEY, terminal.save(new CompoundTag()));
		}
	}

	/** The terminal in the worn ring, to be changed in place, or empty. It has the ring's link. */
	public static ItemStack live(Player player) {
		ItemStack ring = Rings.peek(player);
		CompoundTag contents = contents(ring);
		if (contents == null) {
			LIVE.remove(player);
			return ItemStack.EMPTY;
		}
		Live live = LIVE.get(player);
		if (live == null || !live.contents.equals(contents)) {
			live = new Live(contents);
			LIVE.put(player, live);
		}
		Tag link = ring.getTag().get(LINK);
		if (link != null && !live.stack.isEmpty() && !link.equals(live.stack.getOrCreateTag().get(LINK))) {
			live.stack.getOrCreateTag().put(LINK, link.copy());
		}
		return live.stack;
	}

	/** Saves what a terminal changed on the worn ring. Server only: the client is told by the server. */
	public static void settle(Player player) {
		Live live = LIVE.get(player);
		if (live == null || player.level().isClientSide() || ItemStack.matches(live.stack, live.saved)) {
			return;
		}
		WornStack worn = Rings.unsettled(player);
		CompoundTag contents = worn == null ? null : contents(worn.stack());
		if (contents == null || !live.contents.equals(contents)) {
			LIVE.remove(player);
			return;
		}
		put(worn.stack(), live.stack);
		CompoundTag now = contents(worn.stack());
		worn.save();
		if (now != null && now.equals(contents(Rings.peek(player)))) {
			live.contents = now.copy();
			live.saved = live.stack.copy();
		}
	}

	/** Whether the ring's Signal Card carries it, and the terminal inside, to any place while it has power. */
	public static boolean signal(ItemStack ring) {
		return MeRingItem.signal(ring) && ((MeRingItem) ring.getItem()).getAECurrentPower(ring) > 0;
	}
}
