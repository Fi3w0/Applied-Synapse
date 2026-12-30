package com.fiw.synapse.grid;

import java.util.Comparator;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.DeviceText;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.parts.PartHelper;
import appeng.parts.AEBasePart;
import appeng.util.SettingsFrom;

/**
 * One cable part, by its dimension, its block and the side it sits on: how our device lists name a row.
 * Minecraft's own direction codec would turn a forged side into a real one, ours refuses it.
 */
public record PartTarget(ResourceKey<Level> dimension, BlockPos pos, Direction side) {
	public static final StreamCodec<ByteBuf, PartTarget> STREAM_CODEC = StreamCodec.composite(
			ResourceKey.streamCodec(Registries.DIMENSION), PartTarget::dimension,
			BlockPos.STREAM_CODEC, PartTarget::pos,
			EnumCodecs.of(Direction.class), PartTarget::side,
			PartTarget::new);

	/** By place, to order rows that are equal otherwise. */
	public static final Comparator<PartTarget> ORDER = Comparator
			.comparing(PartTarget::dimension, PartTarget::compareDimensions)
			.thenComparingInt(target -> target.pos.getX())
			.thenComparingInt(target -> target.pos.getY())
			.thenComparingInt(target -> target.pos.getZ())
			.thenComparing(PartTarget::side);

	/** Nearly always the same one, and keys are shared, so the names are rarely needed. */
	private static int compareDimensions(ResourceKey<Level> a, ResourceKey<Level> b) {
		return a == b ? 0 : a.identifier().toString().compareTo(b.identifier().toString());
	}

	public static PartTarget of(AEBasePart part) {
		return new PartTarget(part.getLevel().dimension(), part.getBlockEntity().getBlockPos(), part.getSide());
	}

	/** Where to look for it. A quantum bridge can put one network in several dimensions. */
	public GlobalPos place() {
		return GlobalPos.of(dimension, pos);
	}

	/** The part there now, or null when it is unloaded, of another kind or on another network. */
	@Nullable
	public <T> T find(IGrid grid, MinecraftServer server, Class<T> type) {
		ServerLevel level = server.getLevel(dimension);
		if (level != null && level.isLoaded(pos) && PartHelper.getPart(level, pos, side) instanceof AEBasePart part
				&& type.isInstance(part)) {
			IGridNode node = part.getGridNode();
			return node != null && node.getGrid() == grid ? type.cast(part) : null;
		}
		return null;
	}

	/** True for a part on a cable, not one on its way in or out of the world. */
	public static boolean isPlaced(AEBasePart part) {
		return part.getHost() != null && part.getBlockEntity() != null && part.getLevel() instanceof ServerLevel;
	}

	public static boolean isActive(AEBasePart part) {
		IGridNode node = part.getGridNode();
		return node != null && node.isActive();
	}

	/** The name a player gave the part, or empty. */
	public static String customName(AEBasePart part) {
		Component name = part.getCustomName();
		return name == null ? "" : DeviceText.cleanName(name.getString());
	}

	/** Names the part as an anvil would name its item. Blank text takes the name away. */
	public static void rename(AEBasePart part, String rawName) {
		String name = DeviceText.cleanName(rawName);
		DataComponentMap.Builder settings = DataComponentMap.builder();
		if (!name.isEmpty()) {
			settings.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		}
		part.importSettings(SettingsFrom.DISMANTLE_ITEM, settings.build(), null);
		part.getHost().markForSave();
	}
}
