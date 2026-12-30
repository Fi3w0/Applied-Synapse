package com.fiw.synapse.fabric.ring;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.fabric.Payloads;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLookData;
import com.fiw.synapse.ring.WornStack;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;


/**
 * The ring slot, the Totem backup's cooldown and the ring's look, kept on the player. Fabric has no attachments on
 * this version, so the player carries them; they are saved where later versions of Fabric look for ours.
 */
public final class RingAttachments {
	/** Where Fabric keeps the attachments of later versions in a player's file, and ours among them. */
	private static final String ATTACHMENTS = "fabric:attachments";
	private static final String DATA = AppliedSynapse.id("ring_data").toString();

	/** Every player, through a mixin. */
	public interface Holder {
		PlayerRingData synapse$ringData();
	}

	public static void save(Player player, CompoundTag tag) {
		CompoundTag all = tag.getCompound(ATTACHMENTS);
		all.put(DATA, data(player).save());
		tag.put(ATTACHMENTS, all);
	}

	public static void load(Player player, CompoundTag tag) {
		data(player).load(tag.getCompound(ATTACHMENTS).getCompound(DATA));
	}

	public static final class PlayerRingData {
		private ItemStack slot = ItemStack.EMPTY;
		private long totemReady;
		private RingLookData look = RingLookData.NONE;

		public ItemStack slot() {
			return slot;
		}

		public void setSlot(ItemStack stack) {
			this.slot = stack == null ? ItemStack.EMPTY : stack;
		}

		public long totemReady() {
			return totemReady;
		}

		public void setTotemReady(long tick) {
			this.totemReady = tick;
		}

		public RingLookData look() {
			return look;
		}

		public void setLook(RingLookData look) {
			this.look = look == null ? RingLookData.NONE : look;
		}

		CompoundTag save() {
			CompoundTag tag = new CompoundTag();
			if (!slot.isEmpty()) {
				tag.put("ring_slot", slot.save(new CompoundTag()));
			}
			if (totemReady > 0) {
				tag.putLong("totem_ready", totemReady);
			}
			return tag;
		}

		void load(CompoundTag tag) {
			slot = tag.contains("ring_slot") ? ItemStack.of(tag.getCompound("ring_slot")) : ItemStack.EMPTY;
			totemReady = tag.getLong("totem_ready");
		}
	}

	public record LookSync(int entityId, RingLookData look) {
		static final BufCodec<FriendlyByteBuf, LookSync> CODEC = BufCodec.of(
				(buf, msg) -> {
					buf.writeVarInt(msg.entityId);
					RingLookData.STREAM_CODEC.encode(buf, msg.look);
				},
				buf -> new LookSync(buf.readVarInt(), RingLookData.STREAM_CODEC.decode(buf)));
	}

	public static RingLookData lookOf(Player player) {
		return data(player).look();
	}

	/** On this side only, nobody else is told. */
	public static void setLook(Player player, RingLookData look) {
		data(player).setLook(look);
	}

	static PlayerRingData data(Player player) {
		return ((Holder) player).synapse$ringData();
	}

	static void register() {
		Payloads.playToClientClass(LookSync.class, LookSync.CODEC, msg -> {
			Player viewer = Payloads.localPlayer.get();
			if (viewer != null && viewer.level.getEntity(msg.entityId()) instanceof Player player) {
				data(player).setLook(msg.look());
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> syncSelf(handler.player));
		// After a death or a trip through the End.
		ServerPlayerEvents.COPY_FROM.register((old, player, alive) -> data(player).load(data(old).save()));
		ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> {
			// Nobody has seen the new body yet. The ring notices and shows itself and its cooldown again.
			data(player).setLook(RingLookData.NONE);
			syncSelf(player);
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> syncSelf(player));
		RingContent.slot = new RingContent.RingSlot() {
			@Override
			public ItemStack get(Player player) {
				return data(player).slot();
			}

			@Override
			public void set(Player player, ItemStack stack) {
				data(player).setSlot(stack);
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
				return data(player).totemReady();
			}

			@Override
			public void set(Player player, long gameTime) {
				data(player).setTotemReady(gameTime);
			}
		};
		RingContent.look = new RingContent.RingLook() {
			@Override
			public RingLookData of(Player player) {
				return data(player).look();
			}

			@Override
			public boolean isWorn(Player player) {
				return data(player).look().worn();
			}

			@Override
			public void setWorn(Player player, boolean worn) {
				PlayerRingData d = data(player);
				RingLookData next = new RingLookData(worn, d.look().pulse());
				d.setLook(next);
				syncLook(player, next);
			}

			@Override
			public void pulse(Player player) {
				PlayerRingData d = data(player);
				RingLookData next = new RingLookData(true, player.level.getGameTime());
				d.setLook(next);
				syncLook(player, next);
			}
		};
	}

	public static void comesIntoView(ServerPlayer viewer, Player wearer) {
		send(viewer, wearer, data(wearer).look());
	}

	private static void syncSelf(ServerPlayer player) {
		send(player, player, data(player).look());
	}

	private static void send(ServerPlayer viewer, Player wearer, RingLookData look) {
		ServerPlayNetworking.send(viewer, Payloads.CHANNEL, Payloads.write(new LookSync(wearer.getId(), look)));
	}

	private static void syncLook(Player player, RingLookData look) {
		if (player instanceof ServerPlayer self) {
			send(self, self, look);
			PlayerLookup.tracking(self).stream().filter(viewer -> viewer != self).forEach(viewer -> send(viewer, self, look));
		}
	}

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
