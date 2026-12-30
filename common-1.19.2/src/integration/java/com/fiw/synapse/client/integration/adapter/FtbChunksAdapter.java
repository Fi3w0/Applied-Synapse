package com.fiw.synapse.client.integration.adapter;

import java.util.List;

import com.fiw.synapse.client.integration.MapPoint;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingPalette;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.NetworkMarker;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingStatusPayload;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector4f;

import dev.ftb.mods.ftbchunks.client.MapType;
import dev.ftb.mods.ftbchunks.integration.MapIcon;
import dev.ftb.mods.ftbchunks.integration.MapIconEvent;
import dev.ftb.mods.ftbchunks.integration.RefreshMinimapIconsEvent;
import dev.ftb.mods.ftblibrary.util.TooltipList;

/**
 * Optional client-only FTB Chunks integration, isolated in one class and loaded only when
 * {@code ftbchunks} is present. FTB Chunks saves every waypoint it has on this version, and its files
 * are not ours to write: ring waypoints and team marks are icons on its two maps, and the ring's own
 * beacons stay in the world. It has no place for a line of ours under its minimap yet.
 */
public final class FtbChunksAdapter {
	private static final MapIcon ACCENT = new CyberAccent();
	private static List<MapPoint> shown = List.of();
	private static NetworkMapPayload shownMap;

	private FtbChunksAdapter() {
	}

	/** Subscribes to FTB Chunks client events and to Applied Synapse's client network view. */
	public static void register() {
		MapIconEvent.MINIMAP.register(FtbChunksAdapter::onMapIcons);
		MapIconEvent.LARGE_MAP.register(FtbChunksAdapter::onMapIcons);
		NetworkMapView.addListener(FtbChunksAdapter::refresh);
	}

	private static void onMapIcons(MapIconEvent event) {
		if (event.mapType == MapType.MINIMAP) {
			event.add(ACCENT);
		}
		for (MapPoint point : MapPoint.current()) {
			if (point.dimension().equals(event.getDimension())) {
				event.add(new PlaceIcon(point.pos(), point.name(), point.rgb(), true));
			}
		}
		NetworkMapPayload map = NetworkMapView.current();
		if (!map.active() || !RingView.status().worn()) {
			return;
		}
		ResourceKey<Level> dimension = event.getDimension();
		if (!map.dimension().equals(dimension)) {
			return;
		}
		for (NetworkMarker marker : map.markers()) {
			event.add(new PlaceIcon(new BlockPos(marker.x(), marker.y(), marker.z()), marker.label(),
					marker.kind().rgb(), false));
		}
	}

	private static void refresh() {
		// The ring reports every second: only a change is worth collecting the icons again.
		if (MapPoint.current().equals(shown) && NetworkMapView.current().equals(shownMap)) {
			return;
		}
		RefreshMinimapIconsEvent.trigger();
		shown = MapPoint.current();
		shownMap = NetworkMapView.current();
	}

	/** A square in the colour of what stands there; places the player follows stay on the minimap's edge. */
	private static final class PlaceIcon extends MapIcon {
		private final BlockPos pos;
		private final String name;
		private final int rgb;
		private final boolean followed;

		private PlaceIcon(BlockPos pos, String name, int rgb, boolean followed) {
			this.pos = pos;
			this.name = name;
			this.rgb = rgb;
			this.followed = followed;
		}

		@Override
		public String toString() {
			return "PlaceIcon[pos=" + pos + ", name=" + name + ", rgb=" + rgb + ", followed=" + followed + "]";
		}

		@Override
		public Vec3 getPos(float delta) {
			return Vec3.atCenterOf(pos);
		}

		@Override
		public boolean isIconOnEdge(MapType mapType, boolean outsideVisibleArea) {
			return followed && mapType.isMinimap() && outsideVisibleArea;
		}

		@Override
		public boolean isVisible(MapType mapType, double distanceToPlayer, boolean outsideVisibleArea) {
			return !mapType.isWorldIcon();
		}

		@Override
		public void addTooltip(TooltipList list) {
			list.add(Component.literal(name));
		}

		@Override
		public void draw(MapType mapType, PoseStack poses, int x, int y, int w, int h,
				boolean outsideVisibleArea, int iconAlpha) {
			GuiGraphics graphics = new GuiGraphics(poses);
			int alpha = com.fiw.synapse.Numbers.clamp(iconAlpha, 0, 255) << 24;
			int border = alpha | (RingPalette.OUTLINE & 0xFFFFFF);
			int fill = alpha | (rgb & 0xFFFFFF);
			int pad = Math.max(1, Math.min(w, h) / 4);
			graphics.fill(x + pad - 1, y + pad - 1, x + w - pad + 1, y + h - pad + 1, border);
			graphics.fill(x + pad, y + pad, x + w - pad, y + h - pad, fill);
		}
	}

	/**
	 * FTB Chunks has no minimap layers on this version. Its minimap draws each icon in a unit square
	 * scaled to 1/16 of the map width. A player-centred icon at scale 16 follows the frame,
	 * including when the user moves or resizes it or puts the info rows above it.
	 */
	private static final class CyberAccent extends MapIcon {
		@Override
		public Vec3 getPos(float delta) {
			return Minecraft.getInstance().player.getPosition(delta);
		}

		@Override
		public double getIconScale(MapType type) {
			return 16;
		}

		@Override
		public boolean isVisible(MapType type, double distance, boolean outside) {
			RingStatusPayload status = RingView.status();
			return type == MapType.MINIMAP && status.worn() && status.active(RingCard.HUD);
		}

		@Override
		public void draw(MapType type, PoseStack pose, int x, int y, int w, int h, boolean outside, int alpha) {
			GuiGraphics graphics = new GuiGraphics(pose);
			Vector4f across = new Vector4f(1, 0, 0, 0);
			across.transform(pose.last().pose());
			int size = Math.round(across.x());
			if (size < 1) {
				return;
			}
			var map = NetworkMapView.current();
			int color = map.active() && map.intrusion() != null ? RingPalette.RED : RingPalette.TEAL_DIM;
			int tick = Math.max(4, size / 8);
			pose.pushPose();
			pose.scale(1f / size, 1f / size, 1);
			for (int edge = 0; edge < 2; edge++) {
				int start = edge == 0 ? 0 : size - tick;
				int end = start + tick;
				graphics.fill(start, 0, end, 1, color);
				graphics.fill(start, size - 1, end, size, color);
				graphics.fill(0, start, 1, end, color);
				graphics.fill(size - 1, start, size, end, color);
			}
			pose.popPose();
		}
	}
}
