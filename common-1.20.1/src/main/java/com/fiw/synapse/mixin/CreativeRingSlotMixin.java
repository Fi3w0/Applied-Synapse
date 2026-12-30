package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.ring.RingEquipSlot;

import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** Vanilla drops creative changes to slots past its own; this accepts those of the ring slot. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CreativeRingSlotMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleSetCreativeModeSlot", cancellable = true, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
			shift = At.Shift.AFTER))
	private void synapse$setRingSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo callback) {
		if (RingEquipSlot.setFromCreative(player, packet.getSlotNum(), packet.getItem())) {
			callback.cancel();
		}
	}
}
