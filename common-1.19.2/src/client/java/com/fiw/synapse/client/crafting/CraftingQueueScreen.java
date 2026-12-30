package com.fiw.synapse.client.crafting;

import com.fiw.synapse.client.compat.Tooltips;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.IconAction;
import com.fiw.synapse.client.ae.RowList;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.client.ae.TypedNumber;
import com.fiw.synapse.core.SearchedRows;
import com.fiw.synapse.crafting.queue.CraftingQueueActionPayload;
import com.fiw.synapse.crafting.queue.CraftingQueueMenu;
import com.fiw.synapse.crafting.queue.CraftingQueueSyncPayload;
import com.fiw.synapse.crafting.queue.QueuedCraft;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.api.client.AEStackRendering;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.client.gui.Icon;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.client.gui.widgets.Scrollbar;

/** The craftable items as a terminal grid on the left, the waiting jobs on the right. */
public final class CraftingQueueScreen extends SynapseScreen<CraftingQueueMenu> {
	private static final String KEY = "gui.applied_synapse.crafting_queue.";
	private static final int COLUMNS = 6;
	private static final int SLOT = 18;
	private static final int STATUS_Y = 166;

	private final SearchedRows<CraftingQueueSyncPayload, List<AEKey>> craftables = new SearchedRows<>(
			CraftingQueueScreen::craftableRows);
	/** The list that {@link #selectedCraftable} was last looked up in. */
	@Nullable
	private CraftingQueueSyncPayload selectedIn;
	@Nullable
	private AEKey selectedCraftable;
	private long selectedJobId = -1L;

	private final AETextField search;
	private final AETextField amount;
	private final Button enqueue;
	private final IconAction up;
	private final IconAction down;
	private final IconAction cancel;
	private final IconAction clear;

	/** A waiting job and its place in the queue. */
	private record Job(int place, QueuedCraft craft) {
	}

	public CraftingQueueScreen(CraftingQueueMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
		search = addText("search", Component.translatable(KEY + "search"), Component.translatable(KEY + "search_hint"),
				48);
		amount = addText("amount", Component.translatable(KEY + "amount"), Component.empty(), 16);
		amount.setFilter(TypedNumber::accepts);
		amount.setValue("1");
		enqueue = addAction("enqueue", Component.translatable(KEY + "enqueue"), this::enqueueSelected);
		Tooltips.set(enqueue, Tooltip.create(Component.translatable(KEY + "enqueue_tip")));
		up = icon("moveUp", Icon.ARROW_UP, "move_up",
				() -> send(CraftingQueueActionPayload.moveUp(menu.containerId, selectedJobId)));
		down = icon("moveDown", Icon.ARROW_DOWN, "move_down",
				() -> send(CraftingQueueActionPayload.moveDown(menu.containerId, selectedJobId)));
		cancel = icon("cancel", Icon.CLEAR, "cancel",
				() -> send(CraftingQueueActionPayload.cancel(menu.containerId, selectedJobId)));
		clear = icon("clear", Icon.CONDENSER_OUTPUT_TRASH, "clear",
				() -> send(CraftingQueueActionPayload.clear(menu.containerId)));

		Scrollbar craftBar = widgets.addScrollBar("craftablesScroll", Scrollbar.SMALL);
		widgets.add("craftables", new RowList<>(SLOT, craftBar,
				() -> craftables.of(view(), search.getValue()), this::drawCraftables)
				.plain()
				.onClick((row, x, width, button) -> selectedCraftable = at(row, x))
				.tooltip((row, x, width) -> at(row, x) == null ? null : AEStackRendering.getTooltip(at(row, x)))
				.whenEmpty(() -> Component.translatable(KEY + (!view().online() ? "offline"
						: view().craftables().isEmpty() ? "no_craftables" : "no_match"))));
		Scrollbar queueBar = widgets.addScrollBar("queueScroll", Scrollbar.SMALL);
		widgets.add("queue", new RowList<>(SLOT, queueBar, this::jobs, this::drawJob)
				.selected(job -> job.craft().id() == selectedJobId)
				.onClick((job, x, width, button) -> selectedJobId = job.craft().id())
				.tooltip((job, x, width) -> List.of(job.craft().what().getDisplayName(),
						Component.literal("x" + job.craft().what().formatAmount(job.craft().amount(), AmountFormat.FULL))))
				.whenEmpty(() -> Component.translatable(KEY + "queue_empty")));
	}

	private IconAction icon(String id, Icon icon, String name, Runnable action) {
		IconAction button = new IconAction(icon, action, Component.translatable(KEY + name));
		widgets.add(id, button);
		return button;
	}

	private CraftingQueueSyncPayload view() {
		return menu.snapshot().get();
	}

	private static List<List<AEKey>> craftableRows(CraftingQueueSyncPayload view, String typed) {
		if (!view.online()) {
			return List.of();
		}
		String query = typed.trim().toLowerCase(Locale.ROOT);
		// "@name" searches by mod, as in AE2's terminals.
		List<AEKey> keys = query.isEmpty() ? view.craftables() : view.craftables().stream()
				.filter(key -> query.startsWith("@") ? key.getId().getNamespace().contains(query.substring(1))
						: key.getDisplayName().getString().toLowerCase(Locale.ROOT).contains(query)
						|| key.getId().toString().toLowerCase(Locale.ROOT).contains(query))
				.toList();
		List<List<AEKey>> rows = new ArrayList<>();
		for (int i = 0; i < keys.size(); i += COLUMNS) {
			rows.add(keys.subList(i, Math.min(keys.size(), i + COLUMNS)));
		}
		return rows;
	}

	@Nullable
	private static AEKey at(List<AEKey> row, int x) {
		return x / SLOT < row.size() ? row.get(x / SLOT) : null;
	}

	private void drawCraftables(GuiGraphics g, List<AEKey> row, int x, int y, int width) {
		for (int i = 0; i < row.size(); i++) {
			AePaint.slot(g, x + i * SLOT, y);
			AePaint.key(g, row.get(i), x + i * SLOT + 1, y + 1);
			if (row.get(i).equals(selectedCraftable)) {
				g.fill(x + i * SLOT + 1, y + 1, x + i * SLOT + 17, y + 17, 0x669CD3FF);
				g.renderOutline(x + i * SLOT, y, SLOT, SLOT, 0xFFDAFFFF);
			}
		}
	}

	private List<Job> jobs() {
		List<Job> jobs = new ArrayList<>();
		for (QueuedCraft craft : view().queue()) {
			jobs.add(new Job(jobs.size() + 1, craft));
		}
		return jobs;
	}

	private void drawJob(GuiGraphics g, Job job, int x, int y, int width) {
		AEKey what = job.craft().what();
		AePaint.key(g, what, x + 1, y);
		// The amount always shows; the row's tooltip has a name that is cut.
		String count = "x" + what.formatAmount(job.craft().amount(), AmountFormat.SLOT);
		int countX = x + width - 3 - font.width(count);
		g.drawString(font, count, countX, y + 4, text(), false);
		g.drawString(font, TextFit.cut(font, what.getDisplayName(), countX - x - 23), x + 20, y + 4, text(), false);
	}

	private void enqueueSelected() {
		if (selectedCraftable != null) {
			send(CraftingQueueActionPayload.enqueue(menu.containerId, selectedCraftable,
					parseAmount(amount.getValue()) * selectedCraftable.getAmountPerUnit()));
		}
	}

	/** The typed number of units; the server refuses one out of range. */
	private static long parseAmount(String raw) {
		return raw.isBlank() ? 1L : TypedNumber.parseUpTo(raw, Integer.MAX_VALUE).orElse(0);
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		if (view() != selectedIn) {
			selectedIn = view();
			if (selectedCraftable != null && !selectedIn.craftables().contains(selectedCraftable)) {
				selectedCraftable = null;
			}
		}
		boolean online = view().online();
		List<QueuedCraft> queue = view().queue();
		boolean hasJob = online && queue.stream().anyMatch(job -> job.id() == selectedJobId);
		boolean readable = parseAmount(amount.getValue()) > 0;
		mark(amount, readable);
		enqueue.active = online && selectedCraftable != null && readable;
		up.active = hasJob && queue.get(0).id() != selectedJobId;
		down.active = hasJob && queue.get(queue.size() - 1).id() != selectedJobId;
		cancel.active = hasJob;
		clear.active = online && !queue.isEmpty();
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (getFocused() == amount && (keyCode == 257 || keyCode == 335)) {
			enqueueSelected();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		// Without any CPU the jobs wait for good, so that is said here and not only as 0/0.
		boolean works = view().online() && view().totalCpus() > 0;
		Component cpus = works ? Component.translatable(KEY + "cpus", view().busyCpus(), view().totalCpus())
				: Component.translatable(KEY + (view().online() ? "no_cpus" : "offline_short"));
		TextFit.pair(g, font, title, cpus, 8, 6, imageWidth - 16, text(), works ? text() : error());
		label(g, Component.translatable(KEY + "waiting", view().queue().size()), 134, 20, 114);
		Component status = !view().online() ? Component.translatable(KEY + "offline")
				: view().lastStatus().getString().isEmpty()
						? Component.translatable(KEY + (view().craftables().isEmpty() ? "patterns_hint" : "idle_hint"))
				: view().lastStatus();
		int y = STATUS_Y + (TextFit.height(font, status, 232, 18) > 8 ? 2 : 7);
		TextFit.box(g, font, status, 12, y, 232, 18, view().lastError() ? 0xFF8A1500 : text());
	}

	@Override
	public void drawBG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY,
			float partialTicks) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawBG(poses, offsetX, offsetY, mouseX, mouseY, partialTicks);
		AePaint.well(g, offsetX + 8, offsetY + STATUS_Y, 240, 21);
	}
}
