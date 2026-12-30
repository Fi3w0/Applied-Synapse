package com.fiw.synapse.forge.ring;

import com.fiw.synapse.forge.ClientPacketAccess;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.forge.Payloads;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLookData;
import com.fiw.synapse.ring.WornStack;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.PacketDistributor;

/**
 * The ring slot, the Totem backup's cooldown and the ring's look, kept as a player capability on Forge 1.20.1.
 */
public final class RingAttachments {
	private static final ResourceLocation CAP_ID = AppliedSynapse.id("ring_data");
	public static final Capability<PlayerRingData> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {
	});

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

	private static final class Provider implements ICapabilitySerializable<CompoundTag> {
		private final PlayerRingData data = new PlayerRingData();
		private LazyOptional<PlayerRingData> optional = LazyOptional.of(() -> data);

		@Override
		public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
			return CAPABILITY.orEmpty(cap, optional);
		}

		@Override
		public CompoundTag serializeNBT() {
			return data.save();
		}

		@Override
		public void deserializeNBT(CompoundTag nbt) {
			data.load(nbt);
		}

		void invalidate() {
			optional.invalidate();
			// Forge revives the capabilities of a player who died or left the End, and asks again.
			optional = LazyOptional.of(() -> data);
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

	static PlayerRingData data(Player player) {
		return player.getCapability(CAPABILITY).orElseGet(PlayerRingData::new);
	}

	static void register(IEventBus modBus) {
		modBus.addListener((RegisterCapabilitiesEvent event) -> event.register(PlayerRingData.class));
		Payloads.playToClientClass(LookSync.class, LookSync.CODEC, msg -> {
			Player viewer = ClientPacketAccess.localPlayer();
			if (viewer != null && viewer.level().getEntity(msg.entityId()) instanceof Player player) {
				data(player).setLook(msg.look());
			}
		});

		var bus = MinecraftForge.EVENT_BUS;
		bus.addGenericListener(Entity.class, (AttachCapabilitiesEvent<Entity> event) -> {
			if (event.getObject() instanceof Player) {
				Provider provider = new Provider();
				event.addCapability(CAP_ID, provider);
				event.addListener(provider::invalidate);
			}
		});
		bus.addListener((PlayerEvent.Clone event) -> {
			event.getOriginal().reviveCaps();
			try {
				PlayerRingData oldData = data(event.getOriginal());
				PlayerRingData newData = data(event.getEntity());
				newData.setSlot(oldData.slot().copy());
				newData.setTotemReady(oldData.totemReady());
			} finally {
				event.getOriginal().invalidateCaps();
			}
		});
		bus.addListener((PlayerEvent.StartTracking event) -> {
			if (event.getTarget() instanceof Player target && event.getEntity() instanceof ServerPlayer viewer) {
				Payloads.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer),
						new LookSync(target.getId(), data(target).look()));
			}
		});
		bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> syncSelf(event.getEntity()));
		bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> syncSelf(event.getEntity()));
		bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> syncSelf(event.getEntity()));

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
				RingLookData next = new RingLookData(true, player.level().getGameTime());
				d.setLook(next);
				syncLook(player, next);
			}
		};
	}

	private static void syncSelf(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			Payloads.CHANNEL.send(PacketDistributor.PLAYER.with(() -> serverPlayer),
					new LookSync(player.getId(), data(player).look()));
		}
	}

	private static void syncLook(Player player, RingLookData look) {
		if (!player.level().isClientSide() && player instanceof ServerPlayer) {
			Payloads.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
					new LookSync(player.getId(), look));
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
