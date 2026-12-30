package com.fiw.synapse.mixin;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.item.ItemEntity;

/** The one player a dropped item is reserved for, which Minecraft only lets others set. */
@Mixin(ItemEntity.class)
public interface ItemEntityAccessor {
	@Accessor("target")
	@Nullable
	UUID synapse$target();

	/** Who threw it, also when that player is not there any more. */
	@Accessor("thrower")
	@Nullable
	EntityReference<Entity> synapse$thrower();
}
