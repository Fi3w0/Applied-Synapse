package com.fiw.synapse.mixin;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.security.MarkedNode;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import appeng.me.GridNode;

/** Later AE2 versions let a grid service save data with a device. Here the device's node does it for our one mark. */
@Mixin(value = GridNode.class, remap = false)
public abstract class GridNodeMixin implements MarkedNode {
	@Unique
	private static final String SYNAPSE$MARK = "applied_synapse:admitted";

	@Unique
	@Nullable
	private UUID synapse$mark;

	@Override
	@Nullable
	public UUID synapse$mark() {
		return synapse$mark;
	}

	@Override
	public void synapse$mark(UUID station) {
		synapse$mark = station;
	}

	@Inject(method = "loadFromNBT", at = @At("RETURN"))
	private void synapse$loadMark(String name, CompoundTag data, CallbackInfo callback) {
		CompoundTag node = data.getCompound(name);
		synapse$mark = node.hasUUID(SYNAPSE$MARK) ? node.getUUID(SYNAPSE$MARK) : null;
	}

	@Inject(method = "saveToNBT", at = @At("RETURN"))
	private void synapse$saveMark(String name, CompoundTag data, CallbackInfo callback) {
		if (synapse$mark != null && data.contains(name, Tag.TAG_COMPOUND)) {
			data.getCompound(name).putUUID(SYNAPSE$MARK, synapse$mark);
		}
	}
}
