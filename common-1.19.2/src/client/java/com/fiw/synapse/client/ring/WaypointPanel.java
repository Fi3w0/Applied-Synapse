package com.fiw.synapse.client.ring;

import com.fiw.synapse.client.compat.HintBox;
import com.fiw.synapse.client.compat.Tooltips;
import java.util.List;
import java.util.function.Consumer;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.look.HotSpot;
import com.fiw.synapse.client.look.Look;
import com.fiw.synapse.client.look.ScrollList;
import com.fiw.synapse.core.ring.Distance;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.Waypoint;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;

/**
 * The waypoint readout with the field and button that add one. A row shows the distance; under
 * the mouse the distance turns into the cross that removes it.
 */
final class WaypointPanel {
	private static final String KEY = "gui.applied_synapse.ring.";
	private static final int ROWS = 4;
	/** Where a row's distance, and the cross that takes its place, ends. */
	private static final int END_X = 311;
	private static final int MIN_END = 10;
	private static final int MAX_END = 40;
	private static final int[] MARKS = { Look.MAGENTA, Look.CYAN, Look.GREEN, Look.AMBER };

	private final ScrollList list = new ScrollList(187, 135, 126, ROWS, 9);
	private final HotSpot[] removes = new HotSpot[ROWS];
	private final HotSpot add;
	private final HintBox name;
	private final Font font;
	private final int left;

	WaypointPanel(Font font, int left, int top, Consumer<HotSpot> addSpot, Consumer<EditBox> addField) {
		this.font = font;
		this.left = left;
		for (int row = 0; row < ROWS; row++) {
			int index = row;
			removes[row] = new HotSpot(left + END_X - MIN_END, top + list.y + row * list.rowHeight, MIN_END + 1,
					list.rowHeight,
					Component.translatable(KEY + "remove"), () -> remove(index), (g, spot, lit) -> {
						if (lit) {
							spot.wash(g);
						}
					});
			Tooltips.set(removes[row], Tooltip.create(Component.translatable(KEY + "remove")));
			addSpot.accept(removes[row]);
		}
		name = new HintBox(font, left + 190, top + 180, 82, 10, Component.translatable(KEY + "waypoint"));
		name.setBordered(false);
		name.setTextColor(Look.CYAN);
		name.setMaxLength(Waypoint.MAX_NAME);
		TextFit.hint(font, name, Component.translatable(KEY + "waypoint_hint")
				.withStyle(style -> style.withColor(Look.CYAN_DIM & 0xFFFFFF)));
		addField.accept(name);
		add = new HotSpot(left + 279, top + 178, 34, 12, Component.translatable(KEY + "add"), this::add,
				(g, spot, lit) -> {
					if (lit) {
						spot.wash(g);
					}
					TextFit.box(g, font, spot.getMessage(), spot.x + 2, spot.y + 2, 30, 8,
							spot.active ? Look.WHITE : RingPalette.LIP, TextFit.Align.CENTER);
				});
		addSpot.accept(add);
		update();
	}

	EditBox field() {
		return name;
	}

	private static List<Waypoint> waypoints() {
		return RingView.status().waypoints();
	}

	/** Once a tick: the list shrinks and grows with the ring. */
	void update() {
		List<Waypoint> waypoints = waypoints();
		int size = waypoints.size();
		list.clampTo(size);
		for (int row = 0; row < ROWS; row++) {
			removes[row].visible = row < size;
			if (row < size) {
				// Only the distance removes: a click on the name must not.
				int width = endWidth(waypoints.get(list.offset() + row));
				removes[row].x = left + END_X - width;
				removes[row].setWidth(width + 1);
			}
		}
		add.active = RingView.status().worn() && size < Waypoint.MAX;
	}

	private int endWidth(Waypoint waypoint) {
		return com.fiw.synapse.Numbers.clamp(font.width(distance(waypoint.pos())), MIN_END, MAX_END);
	}

	/** Enter saves only what was typed: a second press by habit must not add another. */
	void addTyped() {
		if (!name.getValue().isBlank()) {
			add();
		}
	}

	private void add() {
		if (add.active) {
			RingKeys.saveWaypoint(name.getValue());
			name.setValue("");
		}
	}

	private void remove(int row) {
		int index = list.offset() + row;
		if (index < waypoints().size()) {
			RingKeys.send(new RingActionPayload(Action.REMOVE_WAYPOINT, index, waypoints().get(index).name()));
		}
	}

	/** Scrolls when the mouse, relative to the screen's corner, is on the readout. */
	boolean scroll(double x, double y, double amount) {
		if (!list.contains(x, y)) {
			return false;
		}
		list.scroll(amount, waypoints().size());
		return true;
	}

	/** Draws the rows, relative to the screen's corner. */
	void labels(GuiGraphics g, Font font, int mouseX, int mouseY) {
		List<Waypoint> waypoints = waypoints();
		TextFit.pair(g, font, Component.translatable(KEY + "waypoints"),
				Component.literal(waypoints.size() + "/" + Waypoint.MAX), 189, 125, 122, Look.CYAN_MID, Look.CYAN_DIM);
		if (waypoints.isEmpty()) {
			TextFit.box(g, font, Component.translatable(KEY + (RingView.status().worn()
					? "no_waypoints" : "no_waypoints_ring")), 189, 137, 122, 28, Look.CYAN_DIM);
			return;
		}
		int hovered = list.indexAt(mouseX, mouseY, waypoints.size());
		for (int i = list.offset(); i < waypoints.size() && list.visible(i); i++) {
			Waypoint waypoint = waypoints.get(i);
			int y = list.rowY(i);
			g.fill(184, y + 2, 186, y + 7, MARKS[i % MARKS.length]);
			Component end = i == hovered ? Component.literal("\u2715") : Component.literal(distance(waypoint.pos()));
			int width = endWidth(waypoint);
			TextFit.box(g, font, end, END_X - width, y + 1, width, 8, i == hovered ? Look.MAGENTA : Look.CYAN_MID,
					TextFit.Align.RIGHT);
			TextFit.box(g, font, Component.literal(waypoint.name()), 189, y + 1, END_X - width - 4 - 189, 8, Look.CYAN);
		}
		Look.scrollBar(g, 312, list.y, list.height(), list.offset(), ROWS, waypoints.size());
	}

	/** How far a place is, or dashes when it is in another dimension. */
	static String distance(GlobalPos pos) {
		var player = Minecraft.getInstance().player;
		if (player == null || !player.level.dimension().equals(pos.dimension())) {
			return "--";
		}
		return Distance.text(Math.sqrt(pos.pos().distToCenterSqr(player.position())));
	}
}
