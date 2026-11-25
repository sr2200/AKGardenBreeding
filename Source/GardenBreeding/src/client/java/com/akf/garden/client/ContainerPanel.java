package com.akf.garden.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.Slot;

/** 苗床・種の棚の画面の地（バニラの箱の画面に似せた色を、塗りだけで描く）。 */
final class ContainerPanel {
	static final int BG = 0xFFC6C6C6;
	static final int DARK = 0xFF373737;
	static final int LIGHT = 0xFFFFFFFF;
	static final int SLOT_BG = 0xFF8B8B8B;
	static final int TEXT = 0xFF404040;

	private ContainerPanel() {
	}

	static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, BG);
		g.fill(x, y, x + w - 1, y + 1, LIGHT);
		g.fill(x, y, x + 1, y + h - 1, LIGHT);
		g.fill(x + 1, y + h - 1, x + w, y + h, DARK);
		g.fill(x + w - 1, y + 1, x + w, y + h, DARK);
	}

	static void slot(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x - 1, y - 1, x + 17, y + 17, DARK);
		g.fill(x, y, x + 17, y + 17, LIGHT);
		g.fill(x, y, x + 16, y + 16, SLOT_BG);
	}

	static void slots(GuiGraphicsExtractor g, int left, int top, Iterable<Slot> slots) {
		for (Slot s : slots) slot(g, left + s.x, top + s.y);
	}
}
