package com.fiw.synapse.client.filter;

import com.fiw.synapse.client.compat.Tooltips;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.RowList;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.filter.RuleFilterPayload;
import com.fiw.synapse.filter.RuleFilterPayload.Op;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import appeng.client.gui.implementations.AESubScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.client.gui.widgets.Scrollbar;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;

/** Rule Filter editor: an item's tags on the left, the ordered rules on the right, a new rule below. */
public final class RuleFilterScreen extends SynapseScreen<RuleFilterMenu> {
	private static final String KEY = "gui.applied_synapse.rule_filter.";
	private static final RuleKind[] KINDS = { RuleKind.TAG, RuleKind.ITEM, RuleKind.MOD, RuleKind.ENCHANTED,
			RuleKind.DAMAGED, RuleKind.UNSTACKABLE, RuleKind.COMPONENT, RuleKind.POTION };

	private final AETextField typed;
	private final Button kindButton;
	private final Button allowButton;
	private final Button invertButton;
	private final Button itemButton;
	private final Button modButton;
	private final Button addButton;
	private final Scrollbar tagsBar;
	/** Why the last rule was not added, over the list until something else is typed or picked. */
	@Nullable
	private Component refused;
	private int kind;
	private boolean newAllow = true;
	private ItemStack tagged = ItemStack.EMPTY;
	private List<Rule> listed = List.of();
	private List<RuleRows.Row> rows = List.of();
	private List<String> tags = List.of();

	public RuleFilterScreen(RuleFilterMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
		if (menu.inMachine()) {
			AESubScreen.addBackButton(menu, "back", widgets);
		}
		itemButton = addAction("fromItem", Component.translatable(KEY + "from_item"),
				() -> addFromPicker(RuleKind.ITEM));
		modButton = addAction("fromMod", Component.translatable(KEY + "from_mod"), () -> addFromPicker(RuleKind.MOD));
		tagsBar = widgets.addScrollBar("tagsScroll", Scrollbar.SMALL);
		widgets.add("tags", new RowList<>(RuleRows.HEIGHT, tagsBar, this::tags,
				(g, tag, x, y, width) -> g.drawString(font, TextFit.cut(font, RuleRows.tag(tag, width - 4), width - 4), x + 2, y + 2,
						text(), false))
				.onClick((tag, x, width, button) -> add(RuleKind.TAG, tag))
				.tooltip((tag, x, width) -> List.of(Component.translatable(KEY + "add_tag", tag)))
				.whenEmpty(() -> Component
						.translatable(KEY + (menu.pickerItem().isEmpty() ? "picker_empty" : "no_tags"))));
		Scrollbar rulesBar = widgets.addScrollBar("rulesScroll", Scrollbar.SMALL);
		widgets.add("rules", new RowList<>(RuleRows.HEIGHT, rulesBar, this::rows,
				(g, row, x, y, width) -> RuleRows.draw(g, row, x, y, width, text(), error()))
				.onClick((row, x, width, button) -> edit(RuleRows.action(x, width), row))
				.tooltip((row, x, width) -> RuleRows.tooltip(row, x))
				.whenEmpty(() -> Component.translatable(KEY + "no_rules")));
		invertButton = addAction("invert", Component.empty(),
				() -> send(RuleFilterPayload.invert(menu.containerId, !filter().invert())));
		Tooltips.set(invertButton, Tooltip.create(Component.translatable(KEY + "invert_tip")));
		allowButton = addAction("allow", Component.empty(), () -> newAllow = !newAllow);
		Tooltips.set(allowButton, Tooltip.create(Component.translatable(KEY + "allow_tip")));
		kindButton = addAction("kind", Component.empty(), this::cycleKind);
		typed = addText("text", Component.translatable(KEY + "text"), Component.empty(), Rule.MAX_TEXT);
		typed.setResponder(text -> refused = null);
		addButton = addAction("add", Component.literal("+"), this::addTyped);
		Tooltips.set(addButton, Tooltip.create(Component.translatable(KEY + "add")));
		((AppEngSlot) menu.getSlots(SlotSemantics.CONFIG).get(0))
				.setEmptyTooltip(List.of(Component.translatable(KEY + "picker_tip")));
		showKind();
	}

	@Override
	protected int titleWidth() {
		return menu.inMachine() ? 220 : super.titleWidth();
	}

	private RuleFilter filter() {
		return menu.filter();
	}

	/** Looked over again only when the rules change. */
	private List<RuleRows.Row> rows() {
		List<Rule> rules = filter().rules();
		if (!rules.equals(listed)) {
			listed = rules;
			rows = RuleRows.of(rules);
		}
		return rows;
	}

	/** The tags of the item in the picker, looked up again only when the item changes. */
	private List<String> tags() {
		ItemStack picker = menu.pickerItem();
		if (!ItemStack.isSameItemSameTags(picker, tagged)) {
			tagged = picker.copy();
			tags = TagSource.tagsOf(picker);
			tagsBar.setCurrentScroll(0);
		}
		return tags;
	}

	private void showKind() {
		RuleKind current = KINDS[kind];
		kindButton.setMessage(Component.translatable(KEY + "kind." + current.id()));
		Tooltips.set(kindButton, Tooltip.create(Component.translatable(KEY + "kind_tip." + current.id())));
		boolean takesText = current.needsArgument() || current == RuleKind.COMPONENT;
		typed.setEditable(takesText);
		typed.setPlaceholder(Component.translatable(KEY + "hint." + current.id()));
		if (!takesText) {
			typed.setValue("");
		}
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		allowButton.setMessage(Component.translatable(newAllow ? KEY + "new_allow" : KEY + "new_deny"));
		invertButton.setMessage(Component.translatable(filter().invert() ? KEY + "else_allow" : KEY + "else_deny"));
		boolean full = filter().isFull();
		boolean picked = !menu.pickerItem().isEmpty() && !full;
		addButton.active = !full && (!KINDS[kind].needsArgument() || !typed.getValue().isBlank());
		itemButton.active = picked;
		modButton.active = picked;
	}

	private void cycleKind() {
		kind = (kind + (isHandlingRightClick() ? KINDS.length - 1 : 1)) % KINDS.length;
		showKind();
	}

	private void addFromPicker(RuleKind ruleKind) {
		ItemStack picked = menu.pickerItem();
		if (!picked.isEmpty()) {
			var id = Registry.ITEM.getKey(picked.getItem());
			add(ruleKind, ruleKind == RuleKind.MOD ? id.getNamespace() : id.toString());
		}
	}

	private void addTyped() {
		RuleKind current = KINDS[kind];
		if (current.needsArgument() && typed.getValue().isBlank()) {
			return;
		}
		if (add(current, typed.getValue())) {
			typed.setValue("");
		}
	}

	/** Sends a new rule, or says why it cannot be added; what was typed then stays. */
	private boolean add(RuleKind ruleKind, String text) {
		refused = filter().isFull() ? Component.translatable(KEY + "full", RuleFilter.MAX_RULES)
				: filter().has(Rule.of(ruleKind, text, newAllow)) ? Component.translatable(KEY + "repeated") : null;
		if (refused == null) {
			send(RuleFilterPayload.add(menu.containerId, ruleKind, text, newAllow));
		}
		return refused == null;
	}

	private void edit(Op op, RuleRows.Row row) {
		refused = null;
		if (op != null) {
			send(RuleFilterPayload.edit(menu.containerId, op, row.index(), row.rule()));
		}
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (getFocused() == typed && (keyCode == 257 || keyCode == 335)) {
			addTyped();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawFG(poses, offsetX, offsetY, mouseX, mouseY);
		label(g, Component.translatable(KEY + "tags"), 8, 40, 89);
		TextFit.box(g, font, refused != null ? refused
				: Component.translatable(KEY + "rules", filter().rules().size(), RuleFilter.MAX_RULES), 103, 20, 145, 8,
				refused != null ? error() : text());
	}

	@Override
	public void drawBG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY,
			float partialTicks) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawBG(poses, offsetX, offsetY, mouseX, mouseY, partialTicks);
		frames(g, offsetX, offsetY, SlotSemantics.CONFIG);
	}
}
