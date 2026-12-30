package com.fiw.synapse.grid;

import java.util.Comparator;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.DeviceText;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.parts.PartHelper;
import appeng.parts.AEBasePart;
import appeng.util.CustomNameUtil;
import appeng.util.SettingsFrom;

/**
 * One cable part, by its dimension, its block and the side it sits on: how our device lists name a row.
 */
public record PartTarget(ResourceKey<Level> dimension, BlockPos pos, Direction side) {
	public static final BufCodec<FriendlyByteBuf, PartTarget> STREAM_CODEC = BufCodec.composite(
			BufCodecs.DIMENSION, PartTarget::dimension,
			BufCodecs.BLOCK_POS, PartTarget::pos,
			EnumCodecs.of(Direction.class), PartTarget::side,
			PartTarget::new);

	public static final Comparator<PartTarget> ORDER = Comparator
			.comparing(PartTarget::dimension, PartTarget::compareDimensions)
			.thenComparingInt(target -> target.pos.getX())
			.thenComparingInt(target -> target.pos.getY())
			.thenComparingInt(target -> target.pos.getZ())
			.thenComparing(PartTarget::side);

	private static int compareDimensions(ResourceKey<Level> a, ResourceKey<Level> b) {
		return a == b ? 0 : a.location().toString().compareTo(b.location().toString());
	}

	public static PartTarget of(AEBasePart part) {
		return new PartTarget(part.getLevel().dimension(), part.getBlockEntity().getBlockPos(), part.getSide());
	}

	public GlobalPos place() {
		return GlobalPos.of(dimension, pos);
	}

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

	public static boolean isPlaced(AEBasePart part) {
		return part.getHost() != null && part.getBlockEntity() != null && part.getLevel() instanceof ServerLevel;
	}

	public static boolean isActive(AEBasePart part) {
		IGridNode node = part.getGridNode();
		return node != null && node.isActive();
	}

	public static String customName(AEBasePart part) {
		Component name = part.hasCustomInventoryName() ? part.getCustomInventoryName() : null;
		return name == null ? "" : DeviceText.cleanName(name.getString());
	}

	/** Names the part as an anvil would name its item. Blank text takes the name away. */
	public static void rename(AEBasePart part, String rawName) {
		String name = DeviceText.cleanName(rawName);
		CompoundTag settings = new CompoundTag();
		if (!name.isEmpty()) {
			CustomNameUtil.setCustomName(settings, Component.literal(name));
		}
		part.importSettings(SettingsFrom.DISMANTLE_ITEM, settings, null);
		part.getHost().markForSave();
	}
}
