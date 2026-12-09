package com.akf.garden.menu;

import com.akf.garden.block.BreedingBedBlockEntity;
import com.akf.garden.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 育種の苗床の画面の中身（設計書 5.1.3）：親の株 4・腐葉土 1・目標の札 1・できた種 4 と、持ち物。
 * 「始める」は {@link #BUTTON_START}（バニラのボタンの送り方 {@code clickMenuButton}）。状態と世代は {@link ContainerData} で送る。
 */
public class BreedingBedMenu extends AbstractContainerMenu {
	public static final int BUTTON_START = 0;

	public static final int WIDTH = 176;
	public static final int HEIGHT = 176;
	public static final int TOP_ROW_Y = 20;
	public static final int PARENT_X = 8;
	public static final int OUTPUT_X = 98;
	public static final int MULCH_X = 8;
	public static final int GOAL_X = 30;
	public static final int SECOND_ROW_Y = 44;
	public static final int INVENTORY_Y = 94;

	private final Container container;
	private final ContainerData data;
	private final BlockPos pos;

	/** クライアントで開く時。 */
	public BreedingBedMenu(int containerId, Inventory inventory, BlockPos pos) {
		this(containerId, inventory, new SimpleContainer(BreedingBedBlockEntity.SIZE), new SimpleContainerData(BreedingBedBlockEntity.DATA_COUNT), pos);
	}

	public BreedingBedMenu(int containerId, Inventory inventory, Container container, ContainerData data, BlockPos pos) {
		super(ModMenus.BREEDING_BED, containerId);
		checkContainerSize(container, BreedingBedBlockEntity.SIZE);
		checkContainerDataCount(data, BreedingBedBlockEntity.DATA_COUNT);
		this.container = container;
		this.data = data;
		this.pos = pos;
		container.startOpen(inventory.player);
		for (int i = 0; i < BreedingBedBlockEntity.PARENTS; i++) {
			int slot = i;
			addSlot(new FilterSlot(container, slot, PARENT_X + i * 18, TOP_ROW_Y, Slot.Section.INPUT, s -> BreedingBedBlockEntity.accepts(slot, s), 1));
		}
		addSlot(new FilterSlot(container, BreedingBedBlockEntity.MULCH_SLOT, MULCH_X, SECOND_ROW_Y, Slot.Section.INPUT,
				s -> BreedingBedBlockEntity.accepts(BreedingBedBlockEntity.MULCH_SLOT, s), 64));
		addSlot(new FilterSlot(container, BreedingBedBlockEntity.GOAL_SLOT, GOAL_X, SECOND_ROW_Y, Slot.Section.INPUT,
				s -> BreedingBedBlockEntity.accepts(BreedingBedBlockEntity.GOAL_SLOT, s), 1));
		for (int i = 0; i < BreedingBedBlockEntity.OUTPUTS; i++) {
			addSlot(new FilterSlot(container, BreedingBedBlockEntity.OUTPUT_START + i, OUTPUT_X + i * 18, TOP_ROW_Y, Slot.Section.RESULT, null, 64));
		}
		addStandardInventorySlots(inventory, 8, INVENTORY_Y);
		addDataSlots(data);
	}

	public BlockPos pos() {
		return pos;
	}

	public BreedingBedBlockEntity.Status status() {
		return BreedingBedBlockEntity.Status.byOrdinal(data.get(BreedingBedBlockEntity.DATA_STATUS));
	}

	public int done() {
		return data.get(BreedingBedBlockEntity.DATA_DONE);
	}

	public int target() {
		return data.get(BreedingBedBlockEntity.DATA_TARGET);
	}

	public int progress() {
		return data.get(BreedingBedBlockEntity.DATA_PROGRESS);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (id == BUTTON_START && container instanceof BreedingBedBlockEntity bed) return bed.tryStart();
		return false;
	}

	/** シフトを押してのクリック：苗床の枠から持ち物へ、持ち物からは入れられる苗床の枠へ。 */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		int bedSlots = BreedingBedBlockEntity.SIZE;
		if (index < bedSlots) {
			if (!moveItemStackTo(stack, bedSlots, slots.size(), true)) return ItemStack.EMPTY;
		} else {
			boolean moved = false;
			for (int i = 0; i < BreedingBedBlockEntity.OUTPUT_START && !stack.isEmpty(); i++) {
				if (slots.get(i).mayPlace(stack) && moveItemStackTo(stack, i, i + 1, false)) moved = true;
			}
			if (!moved) return ItemStack.EMPTY;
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
