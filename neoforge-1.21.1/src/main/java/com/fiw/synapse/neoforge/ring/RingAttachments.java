package com.fiw.synapse.neoforge.ring;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLookData;
import com.fiw.synapse.ring.WornStack;
import com.mojang.serialization.Codec;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The ring slot, the Totem backup's cooldown and the ring's look, all kept on the player. The slot is saved and copied on
 * respawn (its ring drops on death like the inventory, see {@link RingEvents}); the look is
 * sent to everyone who can see the player.
 */
public final class RingAttachments {
	private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister
			.create(NeoForgeRegistries.ATTACHMENT_TYPES, AppliedSynapse.MOD_ID);
	public static final Supplier<AttachmentType<ItemStack>> SLOT = TYPES.register("ring_slot",
			() -> AttachmentType.builder(() -> ItemStack.EMPTY)
					.serialize(ItemStack.OPTIONAL_CODEC.fieldOf("stack").codec(), stack -> !stack.isEmpty())
					.copyOnDeath()
					.build());
	public static final Supplier<AttachmentType<RingLookData>> LOOK = TYPES.register("ring_look",
			() -> AttachmentType.builder(() -> RingLookData.NONE)
					.sync(RingLookData.STREAM_CODEC)
					.build());

	/** Copied on death too: dying is no way around the cooldown. */
	public static final Supplier<AttachmentType<Long>> TOTEM_READY = TYPES.register("totem_ready",
			() -> AttachmentType.builder(() -> 0L)
					.serialize(Codec.LONG.fieldOf("tick").codec(), ready -> ready > 0)
					.copyOnDeath()
					.build());

	static void register(IEventBus bus) {
		TYPES.register(bus);
		RingContent.slot = new RingContent.RingSlot() {
			@Override
			public ItemStack get(Player player) {
				return player.getData(SLOT);
			}

			@Override
			public void set(Player player, ItemStack stack) {
				player.setData(SLOT, stack);
			}

			@Override
			public List<WornStack> find(Player player, Predicate<ItemStack> which) {
				ItemStack stack = get(player);
				if (stack.isEmpty() || !which.test(stack)) {
					return List.of();
				}
				return List.of(new WornStack(stack.copy(), new Saver(player, stack.copy())));
			}
		};
		RingContent.wornItems.add(RingContent.slot);
		RingContent.totemReady = new RingContent.TotemReady() {
			@Override
			public long get(Player player) {
				return player.getData(TOTEM_READY);
			}

			@Override
			public void set(Player player, long gameTime) {
				player.setData(TOTEM_READY, gameTime);
			}
		};
		RingContent.look = new RingContent.RingLook() {
			@Override
			public boolean isWorn(Player player) {
				return player.getData(LOOK).worn();
			}

			@Override
			public void setWorn(Player player, boolean worn) {
				player.setData(LOOK, new RingLookData(worn, player.getData(LOOK).pulse()));
			}

			@Override
			public void pulse(Player player) {
				player.setData(LOOK, new RingLookData(true, player.level().getGameTime()));
			}
		};
	}

	/**
	 * Writes a changed copy back only over the stack it was made from. The ring can leave the slot
	 * while a card works, for one because the meal it fed killed its wearer: it must not return then.
	 */
	private static final class Saver implements Consumer<ItemStack> {
		private final Player player;
		private ItemStack current;

		Saver(Player player, ItemStack current) {
			this.player = player;
			this.current = current;
		}

		@Override
		public void accept(ItemStack copy) {
			if (!ItemStack.matches(current, copy) && ItemStack.matches(RingContent.slot.get(player), current)) {
				current = copy.copy();
				RingContent.slot.set(player, copy.copy());
			}
		}
	}

	private RingAttachments() {
	}
}
