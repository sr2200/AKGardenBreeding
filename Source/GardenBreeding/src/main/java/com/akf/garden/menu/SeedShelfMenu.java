package com.akf.garden.menu;

import com.akf.garden.block.SeedShelfBlockEntity;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 種の棚の画面の中身（設計書 5.1.4）：種 27・目標の札 1 と、持ち物。「並べる」は {@link #BUTTON_SORT}。
 */
public class SeedShelfMenu extends AbstractContainerMenu {
	public static final int BUTTON_SORT = 0;

	public static final int WIDTH = 176;
	public static final int HEIGHT = 192;
	public static final int SEEDS_X = 8;
	public static final int SEEDS_Y = 18;
	public static final int GOAL_X = 8;
	public static final int GOAL_Y = 78;
	/** 持ち物の枠の上。札の枠と「並べる」ボタン（GOAL_Y から 18）の下に「インベントリ」の文字が入るように、間を 14 あける。 */
	public static final int INVENTORY_Y = 110;

	private final Container container;
	private final BlockPos pos;

	/** クライアントで開く時。 */
	public SeedShelfMenu(int containerId, Inventory inventory, BlockPos pos) {
		this(containerId, inventory, new SimpleContainer(SeedShelfBlockEntity.SIZE), pos);
	}

	public SeedShelfMenu(int containerId, Inventory inventory, Container container, BlockPos pos) {
		super(ModMenus.SEED_SHELF, containerId);
		checkContainerSize(container, SeedShelfBlockEntity.SIZE);
		this.container = container;
		this.pos = pos;
		container.startOpen(inventory.player);
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				int slot = row * 9 + col;
				addSlot(new FilterSlot(container, slot, SEEDS_X + col * 18, SEEDS_Y + row * 18, Slot.Section.CONTAINER, s -> SeedShelfBlockEntity.accepts(slot, s), 64));
			}
		}
		addSlot(new FilterSlot(container, SeedShelfBlockEntity.GOAL_SLOT, GOAL_X, GOAL_Y, Slot.Section.CONTAINER,
				s -> SeedShelfBlockEntity.accepts(SeedShelfBlockEntity.GOAL_SLOT, s), 1));
		addStandardInventorySlots(inventory, 8, INVENTORY_Y);
	}

	public BlockPos pos() {
		return pos;
	}

	/** 挿してある札の目標（画面で近さを出すのに使う）。 */
	public Goal goal() {
		return GoalTagItem.goalOf(slots.get(SeedShelfBlockEntity.GOAL_SLOT).getItem());
	}

	public boolean hasGoal() {
		return slots.get(SeedShelfBlockEntity.GOAL_SLOT).hasItem();
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (id == BUTTON_SORT && container instanceof SeedShelfBlockEntity shelf) {
			shelf.sort();
			return true;
		}
		return false;
	}

	/** シフトを押してのクリック：棚から持ち物へ、持ち物からは札なら札の枠へ、種なら種の枠へ。 */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		int shelfSlots = SeedShelfBlockEntity.SIZE;
		if (index < shelfSlots) {
			if (!moveItemStackTo(stack, shelfSlots, slots.size(), true)) return ItemStack.EMPTY;
		} else if (SeedShelfBlockEntity.accepts(SeedShelfBlockEntity.GOAL_SLOT, stack)) {
			if (!moveItemStackTo(stack, SeedShelfBlockEntity.GOAL_SLOT, SeedShelfBlockEntity.GOAL_SLOT + 1, false)) return ItemStack.EMPTY;
		} else if (SeedShelfBlockEntity.accepts(0, stack)) {
			if (!moveItemStackTo(stack, 0, SeedShelfBlockEntity.SEEDS, false)) return ItemStack.EMPTY;
		} else {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
		else slot.setChanged();
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		container.stopOpen(player);
	}
}
