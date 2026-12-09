package com.akf.garden.menu;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/** 入れられる物と、1枠に入る数を決めた枠。{@code accepts} が {@code null} なら入れられない（取り出すだけ）。 */
public class FilterSlot extends Slot {
	private final Predicate<ItemStack> accepts;
	private final int max;

	public FilterSlot(Container container, int index, int x, int y, Slot.Section section, Predicate<ItemStack> accepts, int max) {
		super(container, index, x, y, section);
		this.accepts = accepts;
		this.max = max;
	}

	@Override
	public boolean mayPlace(ItemStack stack) {
		return accepts != null && accepts.test(stack);
	}

	@Override
	public int getMaxStackSize() {
		return Math.min(max, super.getMaxStackSize());
	}

	@Override
	public int getMaxStackSize(ItemStack stack) {
		return Math.min(max, super.getMaxStackSize(stack));
	}
}
