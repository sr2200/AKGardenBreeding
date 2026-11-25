package com.akf.garden.block;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.core.goal.GoalDistance;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.menu.SeedShelfMenu;
import com.akf.garden.registry.ModBlockEntities;
import com.akf.garden.registry.ModDataComponents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 種の棚のブロックエンティティ（設計書 5.1.4・10章）：種 27 と目標の札 1 の枠を持つ。札を挿した時と「並べる」を押した時に、
 * 目標に近い順に並べる（同じ種は1つの山にまとめる）。ホッパーは種の枠だけを触る。
 */
public class SeedShelfBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, ExtendedMenuProvider<BlockPos> {
	public static final int SEEDS = 27;
	public static final int GOAL_SLOT = SEEDS;
	public static final int SIZE = SEEDS + 1;

	private static final int[] SEED_SLOTS = new int[SEEDS];

	static {
		for (int i = 0; i < SEEDS; i++) SEED_SLOTS[i] = i;
	}

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

	public SeedShelfBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SEED_SHELF, pos, state);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.ak_garden.seed_shelf");
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new SeedShelfMenu(containerId, inventory, this, worldPosition);
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return worldPosition;
	}

	/** 種の枠は種だけ、札の枠は目標の札だけ。 */
	public static boolean accepts(int slot, ItemStack stack) {
		if (slot == GOAL_SLOT) return stack.getItem() instanceof GoalTagItem;
		return stack.getItem() instanceof GenomeItem item && item.isSeed();
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return accepts(slot, stack);
	}

	/** 札を挿した時は並べ直す（設計書 5.1.4）。 */
	@Override
	public void setItem(int slot, ItemStack stack) {
		super.setItem(slot, stack);
		if (slot == GOAL_SLOT && !stack.isEmpty() && level != null && !level.isClientSide()) sort();
	}

	@Override
	public int[] getSlotsForFace(Direction direction) {
		return SEED_SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
		return slot < SEEDS && accepts(slot, stack);
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
		return slot < SEEDS;
	}

	public Goal goal() {
		return GoalTagItem.goalOf(items.get(GOAL_SLOT));
	}

	/** その種の、札の目標への近さ（0〜100）。遺伝子が無ければ 0。 */
	public static int closeness(Goal goal, ItemStack seed) {
		GenomeData genome = seed.get(ModDataComponents.GENOME);
		return genome == null ? 0 : GoalDistance.closeness(goal, genome.genome(), ColorMap.DEFAULT);
	}

	/**
	 * 並べる：同じ種（付加情報が同じ）を1つの山にまとめ、札があれば目標に近い順に（同じ近さなら前の順のまま）、前から詰める。
	 */
	public void sort() {
		List<ItemStack> stacks = new ArrayList<>();
		for (int i = 0; i < SEEDS; i++) {
			ItemStack s = items.get(i);
			if (s.isEmpty()) continue;
			boolean merged = false;
			for (ItemStack t : stacks) {
				if (ItemStack.isSameItemSameComponents(t, s) && t.getCount() < t.getMaxStackSize()) {
					int move = Math.min(s.getCount(), t.getMaxStackSize() - t.getCount());
					t.grow(move);
					s = s.copyWithCount(s.getCount() - move);
					if (s.isEmpty()) {
						merged = true;
						break;
					}
				}
			}
			if (!merged) stacks.add(s.copy());
		}
		Goal goal = goal();
		if (!goal.isEmpty()) stacks.sort(Comparator.comparingInt((ItemStack s) -> closeness(goal, s)).reversed());
		for (int i = 0; i < SEEDS; i++) items.set(i, i < stacks.size() ? stacks.get(i) : ItemStack.EMPTY);
		setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
	}
}
