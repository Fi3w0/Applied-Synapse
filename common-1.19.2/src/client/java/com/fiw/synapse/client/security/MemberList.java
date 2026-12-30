package com.fiw.synapse.client.security;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.look.Look;
import com.fiw.synapse.client.look.ScrollList;
import com.fiw.synapse.security.StationView.Member;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;

/** Player rows with a face; clicking one trusts or removes that player. */
final class MemberList {
	private static final int BUTTON_WIDTH = 44;

	final ScrollList list;
	/** The label of the button on every row, or null for a cross at the end of the row. */
	@Nullable
	private final Component button;
	private final Component empty;

	MemberList(int x, int y, int width, int rows, int rowHeight, @Nullable Component button, Component empty) {
		this.list = new ScrollList(x, y, width, rows, rowHeight);
		this.button = button;
		this.empty = empty;
	}

	/** Draws in coordinates relative to the window's corner. */
	void draw(GuiGraphics g, Font font, List<Member> members, boolean usable, int mx, int my) {
		list.clampTo(members.size());
		if (members.isEmpty()) {
			TextFit.box(g, font, empty, list.x + 3, list.y + 2, list.width - 6, list.height() - 2, Look.CYAN_DIM);
			return;
		}
		int hovered = usable ? list.indexAt(mx, my, members.size()) : -1;
		int right = list.x + list.width - 3;
		for (int i = list.offset(); i < members.size() && list.visible(i); i++) {
			Member member = members.get(i);
			int y = list.rowY(i);
			int textY = y + (list.rowHeight - 8) / 2;
			if (i == hovered) {
				g.fill(list.x, y, list.x + list.width, y + list.rowHeight, Look.HOVER);
			}
			face(g, member, list.x + 3, textY);
			int end;
			if (button == null) {
				end = right - 6;
				g.drawString(font, "\u2715", end, textY, i == hovered ? Look.RED : Look.MAGENTA, false);
			} else {
				end = right - BUTTON_WIDTH;
				Look.chip(g, end, textY - 1, BUTTON_WIDTH, 10, i == hovered);
				TextFit.box(g, font, button, end + 2, textY, BUTTON_WIDTH - 4, 8, usable ? Look.WHITE : Look.CYAN_DIM,
						TextFit.Align.CENTER);
			}
			TextFit.box(g, font, Component.literal(member.name()), list.x + 14, textY, end - 4 - (list.x + 14), 8,
					button == null ? Look.CYAN : Look.AMBER);
		}
		Look.scrollBar(g, list.x + list.width, list.y, list.height(), list.offset(), list.rows, members.size());
	}

	/** The player's own face while online, else the default one of their id. */
	private static void face(GuiGraphics g, Member member, int x, int y) {
		var connection = Minecraft.getInstance().getConnection();
		var info = connection == null ? null : connection.getPlayerInfo(member.id());
		face(g, info == null ? DefaultPlayerSkin.getDefaultSkin(member.id())
				: info.getSkinLocation(), x,
				y);
	}

	/** The face of a skin and the hat over it, 8 by 8. */
	private static void face(GuiGraphics g, ResourceLocation skin, int x, int y) {
		RenderSystem.enableBlend();
		g.blit(skin, x, y, 8, 8, 8, 8, 64, 64);
		g.blit(skin, x, y, 40, 8, 8, 8, 64, 64);
		RenderSystem.disableBlend();
	}

	@Nullable
	Member clicked(double mx, double my, List<Member> members) {
		int index = list.indexAt(mx, my, members.size());
		return index < 0 ? null : members.get(index);
	}
}
