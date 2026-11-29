package com.akf.garden.block;

import com.akf.garden.breeding.BreedingBedRun;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.menu.BreedingBedMenu;
import com.akf.garden.registry.ModBlockEntities;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;

/**
 * 育種の苗床のブロックエンティティ（設計書 5.1.3・10章）：枠（親の株 4・腐葉土 1・目標の札 1・できた種 4）と、回している集団
 * （{@link BreedingBedRun}）を持つ。遅れて計算する：読み込まれている間、少しずつ時刻を見て、過ぎた時間の分の世代をまとめて進める。
 */
public class BreedingBedBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, ExtendedMenuProvider<BlockPos> {
	public static final int PARENTS = 4;
	public static final int MULCH_SLOT = 4;
	public static final int GOAL_SLOT = 5;
	public static final int OUTPUT_START = 6;
	public static final int OUTPUTS = 4;
	public static final int SIZE = OUTPUT_START + OUTPUTS;
	/** 時刻を見に行く間隔（ティック）。 */
	private static final int CHECK_INTERVAL = 20;

	private static final int[] OUTPUT_SLOTS = {6, 7, 8, 9};
	private static final int[] MULCH_SLOTS = {MULCH_SLOT};

	/** 画面に送る値：状態・進んだ世代・世代の数・次の世代までの進み具合（0〜100）。 */
	public static final int DATA_STATUS = 0, DATA_DONE = 1, DATA_TARGET = 2, DATA_PROGRESS = 3, DATA_COUNT = 4;

	/** 苗床の状態（画面に出す）。 */
	public enum Status {
		/** 同じ系統の株が2つ以上要る。 */
		NEED_PARENTS,
		/** 違う系統の株が入っている。 */
		OTHER_STRAIN,
		/** 腐葉土が要る。 */
		NEED_MULCH,
		/** 始められる。 */
		READY,
		/** 回している。 */
		RUNNING,
		/** 種ができた（取り出すと次を始められる）。 */
		DONE;

		public static Status byOrdinal(int i) {
			Status[] v = values();
			return i >= 0 && i < v.length ? v[i] : NEED_PARENTS;
		}
	}

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private BreedingBedRun run;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			long now = level == null ? 0 : level.getGameTime();
			return switch (index) {
				case DATA_STATUS -> status().ordinal();
				case DATA_DONE -> run == null ? 0 : run.done();
				case DATA_TARGET -> run == null ? 0 : run.target();
				case DATA_PROGRESS -> run == null ? 0 : run.progress(now);
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return DATA_COUNT;
		}
	};

	public BreedingBedBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.BREEDING_BED, pos, state);
	}

	public BreedingBedRun run() {
		return run;
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.ak_garden.breeding_bed");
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
		catchUp();
		return new BreedingBedMenu(containerId, inventory, this, data, worldPosition);
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return worldPosition;
	}

	/** その枠に入れられるか：親の枠は株だけ（品種の作物は種、設計書 5.8）、腐葉土の枠は腐葉土だけ、札の枠は目標の札だけ。できた種の枠には入れられない。 */
	public static boolean accepts(int slot, ItemStack stack) {
		if (slot < PARENTS) return stack.getItem() instanceof GenomeItem item && item.isParent();
		if (slot == MULCH_SLOT) return stack.is(ModItems.MULCH);
		if (slot == GOAL_SLOT) return stack.getItem() instanceof GoalTagItem;
		return false;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return accepts(slot, stack);
	}

	// ---- ホッパー：腐葉土は下以外の面から入れ、できた種は下から取り出す（設計書 5.1.3）

	@Override
	public int[] getSlotsForFace(Direction direction) {
		return direction == Direction.DOWN ? OUTPUT_SLOTS : MULCH_SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
		return direction != Direction.DOWN && slot == MULCH_SLOT && accepts(slot, stack);
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
		return direction == Direction.DOWN && slot >= OUTPUT_START;
	}

	// ---- 状態と始め方

	/** 入れてある親（遺伝子のある株）。系統が違うものも入る。 */
	private List<ItemStack> parentStacks() {
		List<ItemStack> out = new ArrayList<>(PARENTS);
		for (int i = 0; i < PARENTS; i++) {
			ItemStack s = items.get(i);
			if (s.getItem() instanceof GenomeItem item && item.isParent() && s.get(ModDataComponents.GENOME) != null) out.add(s);
		}
		return out;
	}

	private boolean outputsEmpty() {
		for (int i = OUTPUT_START; i < SIZE; i++) {
			if (!items.get(i).isEmpty()) return false;
		}
		return true;
	}

	public Status status() {
		if (run != null) return Status.RUNNING;
		if (!outputsEmpty()) return Status.DONE;
		List<ItemStack> parents = parentStacks();
		if (parents.size() < 2) return Status.NEED_PARENTS;
		BreedFlowerBlock block = ((GenomeItem) parents.getFirst().getItem()).block();
		for (ItemStack s : parents) {
			if (((GenomeItem) s.getItem()).block() != block) return Status.OTHER_STRAIN;
		}
		if (!items.get(MULCH_SLOT).is(ModItems.MULCH)) return Status.NEED_MULCH;
		return Status.READY;
	}

	/** 「始める」を押した時（サーバー）。始められなければ {@code false}。腐葉土を最大 {@link GardenRules#BED_MAX_MULCH} 個使う。 */
	public boolean tryStart() {
		if (!(level instanceof ServerLevel serverLevel) || status() != Status.READY) return false;
		List<ItemStack> stacks = parentStacks();
		BreedFlowerBlock block = ((GenomeItem) stacks.getFirst().getItem()).block();
		List<GenomeData> parents = new ArrayList<>(stacks.size());
		for (ItemStack s : stacks) parents.add(s.get(ModDataComponents.GENOME));
		ItemStack mulch = items.get(MULCH_SLOT);
		int used = Math.min(GardenRules.BED_MAX_MULCH, mulch.getCount());
		mulch.shrink(used);
		run = BreedingBedRun.start(block.strainId(), parents, used, environment(serverLevel), EnvironmentReader.biomeId(serverLevel, scorePos()),
				serverLevel.getGameTime(), Randoms.of(serverLevel.getRandom()));
		setChanged();
		return true;
	}

	/** 点数の環境を見る所：苗床の上（苗床そのものは、ふつうの土として見る）。 */
	private BlockPos scorePos() {
		return worldPosition.above();
	}

	private Environment environment(ServerLevel level) {
		return EnvironmentReader.read(level, scorePos());
	}

	private Goal goal() {
		return GoalTagItem.goalOf(items.get(GOAL_SLOT));
	}

	/** 過ぎた時間の分の世代を進め、最後まで進んだら種を出す（サーバー）。 */
	public void catchUp() {
		if (run == null || !(level instanceof ServerLevel serverLevel)) return;
		advanceTo(run.due(serverLevel.getGameTime()), serverLevel);
	}

	/** 確かめ用：すぐ最後の世代まで進めて種を出す。回していなければ {@code false}。 */
	public boolean finishNow() {
		if (run == null || !(level instanceof ServerLevel serverLevel)) return false;
		advanceTo(run.target(), serverLevel);
		return true;
	}

	private void advanceTo(int generation, ServerLevel level) {
		if (generation <= run.done() && !run.finished()) return;
		Environment env = environment(level);
		Goal goal = goal();
		run = run.advance(generation, goal, env, Randoms.of(level.getRandom()));
		if (run.finished()) {
			Strain strain = ModStrains.byId(run.strain());
			List<GenomeData> seeds = run.seeds(goal, env, Randoms.of(level.getRandom()));
			int slot = OUTPUT_START;
			for (GenomeData seed : seeds) {
				if (strain == null || slot >= SIZE) break;
				ItemStack stack = new ItemStack(strain.seeds());
				stack.set(ModDataComponents.GENOME, seed);
				items.set(slot++, stack);
			}
			run = null;
		}
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, BreedingBedBlockEntity bed) {
		if (bed.run != null && level.getGameTime() % CHECK_INTERVAL == 0) bed.catchUp();
	}

	// ---- 保存

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		run = input.read("run", BreedingBedRun.CODEC).orElse(null);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		if (run != null) output.store("run", BreedingBedRun.CODEC, run);
	}
}
