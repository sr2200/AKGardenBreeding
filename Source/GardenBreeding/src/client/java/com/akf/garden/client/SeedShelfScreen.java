package com.akf.garden.client;

import com.akf.garden.block.SeedShelfBlockEntity;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.menu.SeedShelfMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 種の棚の画面（設計書 5.1.4）：種 27 と目標の札の枠。札がある時は、種の枠の左上に目標への近さ（%）を小さく出し、
 * 説明にも出す（届いている遺伝子と札から、クライアントで計算する。表示だけ）。「並べる」で目標に近い順に並べ直す。
 */
public class SeedShelfScreen extends AbstractContainerScreen<SeedShelfMenu> {
	private static final int SORT_X = 30, SORT_W = 60, SORT_H = 18;

	public SeedShelfScreen(SeedShelfMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, SeedShelfMenu.WIDTH, SeedShelfMenu.HEIGHT);
		inventoryLabelY = SeedShelfMenu.INVENTORY_Y - 11;
	}

	@Override
	protected void init() {
		super.init();
		addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.shelf.sort"), b -> {
			if (minecraft != null && minecraft.gameMode != null) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, SeedShelfMenu.BUTTON_SORT);
			}
		}).bounds(leftPos + SORT_X, topPos + SeedShelfMenu.GOAL_Y - 1, SORT_W, SORT_H).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		ContainerPanel.panel(g, leftPos, topPos, imageWidth, imageHeight);
		ContainerPanel.slots(g, leftPos, topPos, menu.slots);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g) {
		super.extractLabels(g);
		Component hint = menu.hasGoal() ? Component.translatable("screen.ak_garden.shelf.goal", GoalTagItem.describe(menu.goal()))
				: Component.translatable("screen.ak_garden.shelf.no_goal");
		String text = font.plainSubstrByWidth(hint.getString(), imageWidth - SORT_X - SORT_W - 12);
		g.text(font, text, SORT_X + SORT_W + 6, SeedShelfMenu.GOAL_Y + 4, ContainerPanel.TEXT, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		// 近さ（%）を枠に出すかは、クライアントだけの設定（設計書 8.4）。説明の近さはいつも出す
		if (!menu.hasGoal() || !com.akf.garden.client.config.ClientConfig.get().shelfCloseness) return;
		Goal goal = menu.goal();
		g.nextStratum();
		for (int i = 0; i < SeedShelfBlockEntity.SEEDS; i++) {
			Slot slot = menu.slots.get(i);
			if (!slot.hasItem()) continue;
			int closeness = SeedShelfBlockEntity.closeness(goal, slot.getItem());
			g.pose().pushMatrix();
			g.pose().translate(leftPos + slot.x, topPos + slot.y);
			g.pose().scale(0.5f, 0.5f);
			g.text(font, closeness + "%", 1, 1, color(closeness), true);
			g.pose().popMatrix();
		}
	}

	private static int color(int closeness) {
		return closeness >= 90 ? 0xFF7CFC7C : closeness >= 60 ? 0xFFFFFF80 : 0xFFFFB070;
	}

	/** 札がある時は、種の枠の説明に目標への近さを足す。 */
	@Override
	protected void updateSlotWidgets() {
		List<SlotWidget> widgets = new ArrayList<>();
		SlotWidget.TooltipProvider plain = SlotWidget.defaultTooltip(minecraft);
		SlotWidget.TooltipProvider seed = (slot, stack) -> seedTooltip(stack);
		for (Slot slot : menu.slots) {
			widgets.add(new SlotWidget(slot, minecraft, imageWidth, leftPos, topPos, slot.index < SeedShelfBlockEntity.SEEDS ? seed : plain));
		}
		setSlotWidgets(widgets);
	}

	private Tooltip seedTooltip(ItemStack stack) {
		List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(minecraft, stack));
		if (menu.hasGoal()) {
			lines.add(Component.translatable("tooltip.ak_garden.goal.closeness", SeedShelfBlockEntity.closeness(menu.goal(), stack))
					.withStyle(ChatFormatting.GREEN));
		}
		return Tooltip.createForItem(lines, stack);
	}
}
