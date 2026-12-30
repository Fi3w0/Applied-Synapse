package com.fiw.synapse.client.ae;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.DeviceMarker;
import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.core.DeviceText;
import com.fiw.synapse.core.SearchedRows;
import com.fiw.synapse.grid.DeviceList;
import com.fiw.synapse.grid.DeviceRow;
import com.fiw.synapse.grid.PartTarget;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Inventory;

import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.client.gui.widgets.Scrollbar;
import appeng.menu.AEBaseMenu;
import appeng.util.Icons;

/**
 * A searchable list of devices with a name field for the chosen one. A left click chooses a row, a
 * right click marks its device in the world. Subclasses draw the rows and add the other fields.
 */
public abstract class DeviceListScreen<M extends AEBaseMenu, E extends DeviceRow> extends SynapseScreen<M> {
	private static final int ROW = 18;
	private static final int MAX_SEARCH = 64;

	/** Start of this screen's translation keys. */
	private final String key;
	private final SearchedRows<DeviceList<E>, E> rows = new SearchedRows<>(DeviceList::matching);
	private final AETextField search;
	private final RowList<E> list;
	protected final AETextField name;
	private final SyncedText nameText;
	@Nullable
	private PartTarget chosen;

	protected DeviceListScreen(M menu, Inventory inventory, Component title, ScreenStyle style, String key,
			CustomPacketPayload refresh) {
		super(menu, inventory, title, style);
		this.key = key;
		addToLeftToolbar(new IconAction(Icons.SCHEDULING_ROUND_ROBIN, () -> send(refresh), words("refresh")));
		search = addText("search", words("search"), words("search_hint"), MAX_SEARCH);
		Scrollbar bar = widgets.addScrollBar("listScroll", Scrollbar.SMALL);
		list = new RowList<>(ROW, bar, this::shown, this::drawRow)
				.selected(entry -> entry.target().equals(chosen))
				.onClick(this::clickRow)
				.tooltip((entry, x, width) -> DeviceMarker.tooltip(entry.displayName(), entry.target(), rowTip(entry)))
				.whenEmpty(() -> words(devices().online() ? "empty" : "offline"));
		widgets.add("list", list);
		name = addText("name", words("name"), words("name_hint"), DeviceText.MAX_NAME_LENGTH);
		nameText = new SyncedText(name);
	}

	/** What the server last sent. */
	protected abstract DeviceList<E> devices();

	protected abstract void drawRow(GuiGraphicsExtractor g, E entry, int x, int y, int width);

	/** What the tooltip of a row says besides the device's name and place. */
	protected abstract Component rowTip(E entry);

	protected final Component words(String text, Object... values) {
		return Component.translatable(key + text, values);
	}

	/** The rows that match the search. */
	protected final List<E> shown() {
		return rows.of(devices(), search.getValue());
	}

	/** The chosen device, or null when there is none or it is gone. */
	@Nullable
	protected final E chosen() {
		return devices().find(chosen);
	}

	private void clickRow(E entry, int x, int width, int button) {
		if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
			DeviceMarker.show(entry.displayName(), entry.target().place());
		} else {
			clickRow(entry, x);
		}
	}

	/** A left click, {@code x} from the row's left edge. */
	protected void clickRow(E entry, int x) {
		choose(entry);
	}

	/** Puts the device's values in the fields. */
	protected void choose(E entry) {
		chosen = entry.target();
		nameText.show(entry.customName());
	}

	/** Chooses a device that was not clicked and scrolls to it. */
	protected final void reveal(E entry) {
		choose(entry);
		list.reveal(entry);
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		E entry = chosen();
		if (entry != null) {
			nameText.sync(entry.customName());
		}
		name.setEditable(entry != null && devices().online());
	}

	/** The title with the number of devices, and the labels over the two lines of fields. */
	protected final void drawLabels(GuiGraphicsExtractor g, String upper, String lower) {
		TextFit.pair(g, font, title, words("count", devices().entries().size()), 8, 6, imageWidth - 16, text(), text());
		label(g, words(upper), 8, 146, imageWidth - 16);
		label(g, words(lower), 8, 174, imageWidth - 16);
	}
}
