package com.akf.garden.client;

import com.akf.garden.block.BreedingBedBlockEntity;
import com.akf.garden.block.BreedingBedBlockEntity.Status;
import com.akf.garden.menu.BreedingBedMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 育種の苗床の画面（設計書 5.1.3）：親の株 4・腐葉土・目標の札・できた種 4 の枠と、状態・「世代 3 / 8」・次の世代までの棒・「始める」。
 * 中身はサーバーが送る（表示だけ）。
 */
public class BreedingBedScreen extends AbstractContainerScreen<BreedingBedMenu> {
	private static final int BAR_X = 8, BAR_Y = 68, BAR_W = 104, BAR_H = 5;
	private static final int BUTTON_X = 120, BUTTON_Y = 62, BUTTON_W = 48, BUTTON_H = 16;
	private static final int INFO_X = 50;

	private Button startButton;

	public BreedingBedScreen(BreedingBedMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, BreedingBedMenu.WIDTH, BreedingBedMenu.HEIGHT);
		inventoryLabelY = BreedingBedMenu.INVENTORY_Y - 11;
	}

	@Override
	protected void init() {
		super.init();
		startButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.bed.start"), b -> {
			if (minecraft != null && minecraft.gameMode != null) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BreedingBedMenu.BUTTON_START);
			}
		}).bounds(leftPos + BUTTON_X, topPos + BUTTON_Y, BUTTON_W, BUTTON_H).build());
		startButton.active = menu.status() == Status.READY;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (startButton != null) startButton.active = menu.status() == Status.READY;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		ContainerPanel.panel(g, leftPos, topPos, imageWidth, imageHeight);
		ContainerPanel.slots(g, leftPos, topPos, menu.slots);
		// 親 → できた種 の矢印
		int ax = leftPos + BreedingBedMenu.PARENT_X + 4 * 18 + 3, ay = topPos + BreedingBedMenu.TOP_ROW_Y + 7;
		g.fill(ax, ay, ax + 12, ay + 2, ContainerPanel.DARK);
		g.fill(ax + 9, ay - 2, ax + 10, ay + 4, ContainerPanel.DARK);
		g.fill(ax + 10, ay - 1, ax + 11, ay + 3, ContainerPanel.DARK);
		// 次の世代までの棒
		int bx = leftPos + BAR_X, by = topPos + BAR_Y;
		g.fill(bx - 1, by - 1, bx + BAR_W + 1, by + BAR_H + 1, ContainerPanel.DARK);
		g.fill(bx, by, bx + BAR_W, by + BAR_H, ContainerPanel.SLOT_BG);
		Status status = menu.status();
		int filled = status == Status.RUNNING && menu.target() > 0
				? (int) ((menu.done() * 100L + menu.progress()) * BAR_W / (menu.target() * 100L))
				: status == Status.DONE ? BAR_W : 0;
		if (filled > 0) g.fill(bx, by, bx + Math.min(BAR_W, filled), by + BAR_H, 0xFF5AA83F);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g) {
		super.extractLabels(g);
		Status status = menu.status();
		if (status == Status.RUNNING) {
			g.text(font, Component.translatable("screen.ak_garden.bed.generation", menu.done(), menu.target()), INFO_X, 42, ContainerPanel.TEXT, false);
		}
		g.text(font, Component.translatable("screen.ak_garden.bed.status." + status.name().toLowerCase(Locale.ROOT)), INFO_X,
				status == Status.RUNNING ? 52 : 47, status == Status.OTHER_STRAIN ? 0xFFA02020 : ContainerPanel.TEXT, false);
	}

	/** 空いた枠の上では、何を入れる枠かを出す。 */
	@Override
	protected void updateSlotWidgets() {
		List<SlotWidget> widgets = new ArrayList<>();
		SlotWidget.TooltipProvider tooltip = SlotWidget.defaultTooltipWithCustomEmpty(minecraft, this::emptySlotTooltip);
		for (Slot slot : menu.slots) {
			widgets.add(new SlotWidget(slot, minecraft, imageWidth, leftPos, topPos, tooltip));
		}
		setSlotWidgets(widgets);
	}

	private Tooltip emptySlotTooltip(Slot slot) {
		if (slot.index >= BreedingBedBlockEntity.SIZE || !menu.getCarried().isEmpty()) return null;
		String key = slot.index < BreedingBedBlockEntity.PARENTS ? "parent"
				: slot.index == BreedingBedBlockEntity.MULCH_SLOT ? "mulch"
				: slot.index == BreedingBedBlockEntity.GOAL_SLOT ? "goal" : "output";
		return Tooltip.create(Component.translatable("screen.ak_garden.bed.slot." + key));
	}
}
