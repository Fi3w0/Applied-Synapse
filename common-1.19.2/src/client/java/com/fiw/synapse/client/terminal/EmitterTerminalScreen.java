package com.fiw.synapse.client.terminal;

import com.fiw.synapse.client.compat.Tooltips;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.DeviceListScreen;
import com.fiw.synapse.client.ae.IconAction;
import com.fiw.synapse.client.ae.SyncedText;
import com.fiw.synapse.client.ae.TypedNumber;
import com.fiw.synapse.core.CountFormat;
import com.fiw.synapse.core.DeviceText;
import com.fiw.synapse.core.UnitAmount;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.terminal.EmitterEditPayload;
import com.fiw.synapse.terminal.EmitterEntry;
import com.fiw.synapse.terminal.EmitterListPayload;
import com.fiw.synapse.terminal.EmitterTerminalMenu;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.client.gui.Icon;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;

/** Every level emitter of the network in a searchable list, with an editor and a bulk threshold. */
public final class EmitterTerminalScreen extends DeviceListScreen<EmitterTerminalMenu, EmitterEntry> {
	private static final String KEY = "gui.applied_synapse.emitter_terminal.";
	/** The part of a row, from the left, that ticks it. */
	private static final int CHECK_WIDTH = 26;
	private static final Blitter CHECKED = Blitter.texture("guis/checkbox.png", 64, 64).src(0, 40, 22, 12);
	private static final Blitter UNCHECKED = Blitter.texture("guis/checkbox.png", 64, 64).src(0, 28, 22, 12);
	/** Leaves more than half of a row to the name. */
	private static final int MAX_VALUE_W = 80;

	private final Set<PartTarget> checked = new HashSet<>();
	/** The list that {@link #checked} was last compared with. */
	@Nullable
	private EmitterListPayload checkedIn;

	private final AETextField threshold;
	private final AETextField upper;
	private final SyncedText thresholdText;
	private final SyncedText upperText;
	private final AETextField bulk;
	private final Button save;
	private final Button bulkApply;
	private final IconAction selectAll;

	public EmitterTerminalScreen(EmitterTerminalMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style, KEY, EmitterEditPayload.refresh(menu.containerId));
		selectAll = addToLeftToolbar(new IconAction(Icon.PATTERN_TERMINAL_ALL, this::toggleSelectAll,
				words("select_all")));
		threshold = number("threshold", "threshold", Component.empty());
		upper = number("upper", "upper", Component.empty());
		thresholdText = new SyncedText(threshold);
		upperText = new SyncedText(upper);
		save = addAction("save", words("save"), this::saveChosen);
		bulk = number("bulk", "bulk_value", words("bulk_hint"));
		bulkApply = addAction("bulkApply", words("bulk_apply", 0), this::applyBulk);
		Tooltips.set(bulkApply, Tooltip.create(words("bulk_tip")));
	}

	private AETextField number(String id, String name, Component hint) {
		// The largest long, and the point it gets when shown in buckets.
		AETextField field = addText(id, words(name), hint,
				Long.toString(Long.MAX_VALUE).length() + 1);
		field.setFilter(TypedNumber::accepts);
		return field;
	}

	@Override
	protected EmitterListPayload devices() {
		return menu.snapshot().get();
	}

	@Override
	protected Component rowTip(EmitterEntry entry) {
		return words("row_tip", entry.signal());
	}

	@Override
	protected void clickRow(EmitterEntry entry, int x) {
		if (x < CHECK_WIDTH) {
			if (!checked.remove(entry.target())) {
				checked.add(entry.target());
			}
		} else {
			choose(entry);
		}
	}

	@Override
	protected void choose(EmitterEntry entry) {
		super.choose(entry);
		thresholdText.show(UnitAmount.show(entry.threshold(), unit(entry.watched())));
		upperText.show(entry.kind().hasUpperBound() ? UnitAmount.show(entry.upperThreshold(), unit(entry.watched())) : "");
	}

	/** Whether Save can take both numbers; one it cannot take is red. */
	private boolean readable(EmitterEntry entry) {
		return typed(threshold, entry).isPresent() && (!entry.kind().hasUpperBound() || typed(upper, entry).isPresent());
	}

	private static OptionalLong typed(AETextField field, EmitterEntry entry) {
		return TypedNumber.parse(field.getValue(), unit(entry.watched()));
	}

	private void saveChosen() {
		EmitterEntry entry = chosen();
		if (entry == null || !readable(entry)) {
			return;
		}
		String newName = DeviceText.cleanName(name.getValue());
		if (!newName.equals(entry.customName())) {
			send(EmitterEditPayload.rename(menu.containerId, entry.target(), newName));
		}
		long value = typed(threshold, entry).getAsLong();
		long top = entry.kind().hasUpperBound() ? typed(upper, entry).getAsLong() : 0L;
		boolean lowerChanged = value != entry.threshold();
		boolean upperChanged = entry.kind().hasUpperBound() && top != entry.upperThreshold();
		if (lowerChanged || upperChanged) {
			send(EmitterEditPayload.setThreshold(menu.containerId, entry.target(),
					lowerChanged ? value : EmitterEditPayload.KEEP, upperChanged ? top : EmitterEditPayload.KEEP));
		}
	}

	private boolean allChecked(List<EmitterEntry> visible) {
		return !visible.isEmpty() && visible.stream().allMatch(entry -> checked.contains(entry.target()));
	}

	private void toggleSelectAll() {
		List<EmitterEntry> visible = shown();
		List<PartTarget> targets = visible.stream().map(EmitterEntry::target).toList();
		if (allChecked(visible)) {
			targets.forEach(checked::remove);
		} else {
			checked.addAll(targets);
		}
	}

	private void applyBulk() {
		OptionalLong value = TypedNumber.parse(bulk.getValue());
		List<PartTarget> targets = devices().entries().stream().map(EmitterEntry::target).filter(checked::contains)
				.toList();
		if (value.isPresent() && !targets.isEmpty()) {
			send(EmitterEditPayload.bulkThreshold(menu.containerId, targets, value.getAsLong()));
		}
	}

	/** Unticks the emitters that a new list no longer has. */
	private void forgetGone(EmitterListPayload list) {
		if (list == checkedIn) {
			return;
		}
		checkedIn = list;
		if (!checked.isEmpty()) {
			checked.retainAll(list.entries().stream().map(EmitterEntry::target).collect(Collectors.toSet()));
		}
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		forgetGone(devices());
		EmitterEntry entry = chosen();
		boolean editable = entry != null && devices().online();
		if (entry != null) {
			// A bulk change must not leave old numbers here for the next Save to put back.
			thresholdText.sync(entry.threshold(), unit(entry.watched()));
			name(threshold, inUnits(words("threshold"), entry.watched()));
			mark(threshold, typed(threshold, entry).isPresent());
			if (entry.kind().hasUpperBound()) {
				upperText.sync(entry.upperThreshold(), unit(entry.watched()));
				name(upper, inUnits(words("upper"), entry.watched()));
				mark(upper, typed(upper, entry).isPresent());
			}
		}
		threshold.setEditable(editable);
		upper.setVisible(editable && entry.kind().hasUpperBound());
		save.active = editable && readable(entry);

		List<EmitterEntry> visible = shown();
		boolean all = allChecked(visible);
		selectAll.show(all ? Icon.PATTERN_TERMINAL_VISIBLE : Icon.PATTERN_TERMINAL_ALL,
				words(all ? "select_none" : "select_all"));
		selectAll.active = !visible.isEmpty();
		bulkApply.setMessage(words("bulk_apply", checked.size()));
		boolean bulkRead = TypedNumber.parse(bulk.getValue()).isPresent();
		mark(bulk, bulkRead);
		bulkApply.active = devices().online() && !checked.isEmpty() && bulkRead;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if ((keyCode == 257 || keyCode == 335) && getFocused() == bulk) {
			applyBulk();
			return true;
		}
		if ((keyCode == 257 || keyCode == 335) && (getFocused() == name || getFocused() == threshold || getFocused() == upper)) {
			saveChosen();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	protected void drawRow(GuiGraphics g, EmitterEntry entry, int x, int y, int width) {
		(checked.contains(entry.target()) ? CHECKED : UNCHECKED).copy().dest(x + 2, y + 3).blit(g.pose(), 0);
		if (entry.watched() != null) {
			AePaint.key(g, entry.watched(), x + 27, y);
		} else {
			g.renderItem(entry.item().getDefaultInstance(), x + 27, y);
		}
		AePaint.lamp(g, x + width - 12, y + 4, entry.signal() > 0);

		// Huge numbers are shortened; the edit fields have them whole.
		int unit = unit(entry.watched());
		String value = valueText(entry, amount -> UnitAmount.show(amount, unit));
		if (font.width(value) > MAX_VALUE_W) {
			value = valueText(entry, amount -> CountFormat.compact(amount / unit));
		}
		int valueX = x + width - 17 - font.width(value);
		g.drawString(font, value, valueX, y + 4, text(), false);
		g.drawString(font, TextFit.cut(font, Component.literal(label(entry)), valueX - x - 50), x + 46, y + 4, text(), false);
	}

	private static String valueText(EmitterEntry entry, LongFunction<String> number) {
		String symbol = entry.watched() == null ? null : entry.watched().getUnitSymbol();
		String unit = symbol == null ? "" : " " + symbol;
		return entry.kind().hasUpperBound()
				? number.apply(entry.threshold()) + ".." + number.apply(entry.upperThreshold()) + unit + " ["
						+ entry.signal() + "]"
				: number.apply(entry.threshold()) + unit;
	}

	/** What tells rows apart comes first, since the end is cut: the player's name, else the item. */
	private static String label(EmitterEntry entry) {
		if (entry.targetLabel().isEmpty()) {
			return entry.displayName();
		}
		return entry.customName().isEmpty() ? entry.targetLabel()
				: entry.customName() + " (" + entry.targetLabel() + ")";
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		drawLabels(g, "edit_label", "bulk_label");
	}
}
