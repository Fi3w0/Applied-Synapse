package com.fiw.synapse.neoforge.ring;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.fiw.synapse.ring.WornItems;
import com.fiw.synapse.ring.WornStack;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Worn items in Curios slots. Curios exposes them as the entity capability
 * {@code curios:item_handler}; this class creates that capability by name, as AE2 does, so it
 * needs no Curios classes. Only added when Curios is loaded. The ring goes in Curios' ring
 * slot through the item tag {@code curios:ring}.
 */
final class CuriosRing implements WornItems {
	private static final EntityCapability<ResourceHandler<ItemResource>, Void> ITEM_HANDLER = EntityCapability
			.createVoid(Identifier.fromNamespaceAndPath("curios", "item_handler"), ResourceHandler.asClass());

	@Override
	public List<WornStack> find(Player player, Predicate<ItemStack> which) {
		ResourceHandler<ItemResource> handler = player.getCapability(ITEM_HANDLER);
		if (handler == null) {
			return List.of();
		}
		List<WornStack> found = null;
		for (int index = 0; index < handler.size(); index++) {
			ItemResource resource = handler.getResource(index);
			if (resource.isEmpty()) {
				continue;
			}
			int amount = (int) handler.getAmountAsLong(index);
			ItemStack stack = resource.toStack(amount);
			if (which.test(stack)) {
				if (found == null) {
					found = new ArrayList<>(1);
				}
				found.add(new WornStack(stack, new Saver(handler, index, resource, amount)));
			}
		}
		return found == null ? List.of() : found;
	}

	/**
	 * Swaps the slot's stack for the changed copy, or leaves it alone if Curios refuses. It
	 * remembers what it wrote, so the same copy can be saved again.
	 */
	private static final class Saver implements Consumer<ItemStack> {
		private final ResourceHandler<ItemResource> handler;
		private final int slot;
		private ItemResource current;
		private int amount;

		Saver(ResourceHandler<ItemResource> handler, int slot, ItemResource current, int amount) {
			this.handler = handler;
			this.slot = slot;
			this.current = current;
			this.amount = amount;
		}

		@Override
		public void accept(ItemStack copy) {
			ItemResource changed = ItemResource.of(copy);
			if (changed.equals(current) && copy.getCount() == amount) {
				return;
			}
			try (Transaction transaction = Transaction.openRoot()) {
				if (handler.extract(slot, current, amount, transaction) == amount
						&& handler.insert(slot, changed, copy.getCount(), transaction) == copy.getCount()) {
					transaction.commit();
					current = changed;
					amount = copy.getCount();
				}
			}
		}
	}
}
