package com.fiw.synapse.ring.terminal;

import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.Rings;
import com.fiw.synapse.ring.WornStack;
import com.google.common.collect.MapMaker;

import java.util.List;
import java.util.Map;

import appeng.api.ids.AEComponents;
import appeng.items.tools.powered.WirelessTerminalItem;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * The wireless terminal inside a ring. It is saved on the ring, but AE2's terminals change their stack in
 * place (battery, settings, crafting grid). So each player who uses one has a live stack, and
 * {@link #settle} writes it back to the ring before anything else looks at the ring.
 */
public final class RingTerminal {
	/** By the player object, not its id: in single player the client's and the server's share one. */
	private static final Map<Player, Live> LIVE = new MapMaker().weakKeys().makeMap();

	private static final class Live {
		/** What the ring held when the stack was last read or written. */
		private ItemContainerContents contents;
		private final ItemStack stack;
		private ItemStack saved;

		Live(ItemContainerContents contents) {
			this.contents = contents;
			this.stack = contents.copyOne();
			this.saved = stack.copy();
		}
	}

	private RingTerminal() {
	}

	/** AE2's wireless terminals, and those of add-ons, which are built on them. */
	public static boolean fits(ItemStack stack) {
		return stack.getItem() instanceof WirelessTerminalItem;
	}

	/** A copy of the terminal in this ring, or empty. */
	public static ItemStack in(ItemStack ring) {
		ItemContainerContents contents = ring.get(RingContent.terminal.get());
		return contents == null ? ItemStack.EMPTY : contents.copyOne();
	}

	public static void put(ItemStack ring, ItemStack terminal) {
		if (terminal.isEmpty()) {
			ring.remove(RingContent.terminal.get());
		} else {
			ring.set(RingContent.terminal.get(), ItemContainerContents.fromItems(List.of(terminal)));
		}
	}

	/** The terminal in the worn ring, to be changed in place, or empty. It has the ring's link. */
	public static ItemStack live(Player player) {
		ItemStack ring = Rings.peek(player);
		ItemContainerContents contents = ring.get(RingContent.terminal.get());
		if (contents == null) {
			LIVE.remove(player);
			return ItemStack.EMPTY;
		}
		Live live = LIVE.get(player);
		if (live == null || !same(live.contents, contents)) {
			live = new Live(contents);
			LIVE.put(player, live);
		}
		GlobalPos link = ring.get(AEComponents.WIRELESS_LINK_TARGET);
		if (link != null && !link.equals(live.stack.get(AEComponents.WIRELESS_LINK_TARGET))) {
			live.stack.set(AEComponents.WIRELESS_LINK_TARGET, link);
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
		ItemContainerContents contents = worn == null ? null : worn.stack().get(RingContent.terminal.get());
		if (contents == null || !same(live.contents, contents)) {
			LIVE.remove(player);
			return;
		}
		put(worn.stack(), live.stack);
		worn.save();
		ItemContainerContents now = Rings.peek(player).get(RingContent.terminal.get());
		if (now != null && now.equals(worn.stack().get(RingContent.terminal.get()))) {
			live.contents = now;
			live.saved = live.stack.copy();
		}
	}

	private static boolean same(ItemContainerContents one, ItemContainerContents other) {
		return one == other || one.equals(other);
	}

	/** Whether the ring's Signal Card carries it, and the terminal inside, to any place while it has power. */
	public static boolean signal(ItemStack ring) {
		return MeRingItem.signal(ring) && ((MeRingItem) ring.getItem()).getAECurrentPower(ring) > 0;
	}
}
