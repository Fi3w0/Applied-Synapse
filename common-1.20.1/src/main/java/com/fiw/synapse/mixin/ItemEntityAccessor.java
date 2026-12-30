package com.fiw.synapse.mixin;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.item.ItemEntity;

/** What Minecraft only lets others set: the one player an item is reserved for, and who threw it. */
@Mixin(ItemEntity.class)
public interface ItemEntityAccessor {
	@Accessor("target")
	@Nullable
	UUID synapse$target();

	@Accessor("thrower")
	@Nullable
	UUID synapse$thrower();
}
