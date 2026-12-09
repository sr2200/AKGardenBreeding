package com.akf.garden.block;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.breeding.NaturalCrossing;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.component.GenomeData;
import com.akf.garden.component.PollenData;
import com.akf.garden.core.appearance.CropYield;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.strain.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * 品種の作物（設計書 5.8、作物ごとに1つ）。品種の花の仲間で、遺伝子・ブロックエンティティ・育ち方は同じ。違うところ：
 * <ul>
 *   <li>耕地にも植わる（花壇の土の仲間にも）</li>
 *   <li>受粉していない「咲き」（花）は、近くの同じ作物の花粉を受け、無ければ自家受粉する（1株でも実る）</li>
 *   <li>「種」の段（実り）で右クリック・壊すと、取れる作物（バニラのアイテム）と品種の種が出て、作物は無くなる（1年草）</li>
 *   <li>切り花は取れない。株のアイテムは無く、種が株の代わり</li>
 * </ul>
 * 形の染色体の読み替え（早生・収量・種が多い）は {@link CropYield}。
 */
public class BreedCropBlock extends BreedFlowerBlock {
	private static final VoxelShape SPROUT_SHAPE = Block.box(0, 0, 0, 16, 4, 16);
	private static final VoxelShape GROWING_SHAPE = Block.box(0, 0, 0, 16, 9, 16);
	private static final VoxelShape GROWN_SHAPE = Block.box(0, 0, 0, 16, 14, 16);

	private final Item produce;
	private final int[] yields;

	/**
	 * @param produce 取れる作物（バニラのアイテム）
	 * @param yields  収量 少・中・多 の時の数
	 */
	public BreedCropBlock(String strainId, Item produce, int[] yields, Properties properties) {
		super(strainId, properties);
		this.produce = produce;
		this.yields = yields.clone();
	}

	public Item produce() {
		return produce;
	}

	/** 収量 少・中・多 の時の数（写し）。 */
	public int[] yields() {
		return yields.clone();
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return state.getBlock() instanceof FarmlandBlock || super.mayPlaceOn(state, level, pos);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(STAGE)) {
			case SPROUT -> SPROUT_SHAPE;
			case BUD, WITHERED -> GROWING_SHAPE;
			default -> GROWN_SHAPE;
		};
	}

	/** 作物は1年草なので寿命が無い（取り入れで無くなる。設計書 5.8）。 */
	@Override
	protected boolean agesOut(ServerLevel level, BreedFlowerBlockEntity flower, FlowerStage stage, RandomSource random) {
		return false;
	}

	/** 花粉を受ける：近くの咲いた同じ作物から選ぶか、無ければ自家受粉。確率は育つのと同じ。 */
	@Override
	protected void onUnpollinatedBloom(ServerLevel level, BlockPos pos, RandomSource random, Fitness fitness) {
		if (random.nextDouble() >= growthChance(level, pos, fitness)) return;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity crop) || crop.genome() == null || crop.pollen() != null) return;
		GenomeData father = NaturalCrossing.pickFather(level, pos, this, Randoms.of(random));
		crop.setPollen(new PollenData(strainId(), father != null ? father : crop.genome()));
	}

	/** 「種」の段（実り）で右クリックすると取り入れる。しゃがんで素手なら周り 3×3 をまとめて（ほかの人の作物は飛ばす）。 */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(STAGE) != FlowerStage.SEED) return InteractionResult.PASS;
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			List<ItemStack> got = new ArrayList<>();
			boolean together = player.isSecondaryUseActive() && player.getMainHandItem().isEmpty();
			if (!together) {
				if (!harvest(serverPlayer, serverLevel, pos, got, true)) return InteractionResult.FAIL;
			} else {
				int harvested = 0;
				for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
					if (harvest(serverPlayer, serverLevel, p.immutable(), got, p.equals(pos))) harvested++;
				}
				if (harvested == 0) return InteractionResult.FAIL;
			}
			for (ItemStack stack : got) FlowerActions.give(player, stack, level, pos);
			level.playSound(null, pos, SoundEvents.CROP_BREAK.value(), SoundSource.BLOCKS, 1.0f, 1.0f);
		}
		return InteractionResult.SUCCESS;
	}

	/** ハサミでは切り花は取れない（ほかの道具・腐葉土・名札は花と同じ）。 */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
										  BlockHitResult hit) {
		if (stack.is(Items.SHEARS)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	/** 実りの段は取り入れと同じもの、枯れは腐葉土、ほかはその作物の遺伝子のままの種。 */
	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
		if (!(be instanceof BreedFlowerBlockEntity crop)) return List.of();
		if (state.getValue(STAGE) == FlowerStage.SEED) {
			return harvestDrops(params.getLevel(), BlockPos.containing(params.getParameter(LootContextParams.ORIGIN)), state, crop);
		}
		ItemStack drop = FlowerActions.itemFor(this, state, crop.genome(), crop.favorite());
		return drop.isEmpty() ? List.of() : List.of(drop);
	}

	/**
	 * 遊ぶ人が実りの作物を取り入れる（設計書 5.8）：取れる作物と品種の種を {@code into} に足し、作物を無くす。図鑑に種のことを知らせる。
	 * 実りでない・ほかの人の作物を守る設定で取れない時は {@code false}（{@code tell} の時だけ知らせる）。
	 */
	public static boolean harvest(ServerPlayer player, ServerLevel level, BlockPos pos, List<ItemStack> into, boolean tell) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedCropBlock) || state.getValue(STAGE) != FlowerStage.SEED) return false;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity crop)) return false;
		if (!FlowerActions.mayTouch(player, level, pos, tell)) return false;
		GenomeData mother = crop.genome();
		GenomeData father = crop.pollen() != null ? crop.pollen().father() : null;
		boolean fertilized = FlowerbedSoilBlock.isFertilized(level.getBlockState(pos.below()));
		List<ItemStack> got = harvestDrops(level, pos, state, crop);
		if (fertilized && father != null) FlowerbedSoilBlock.useFertilizer(level, pos.below());
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		List<GenomeData> seeds = new ArrayList<>();
		for (ItemStack s : got) if (s.get(ModDataComponents.GENOME) != null) seeds.add(s.get(ModDataComponents.GENOME));
		if (mother != null && father != null) GardenAlmanac.onSeeds(player, mother, father, seeds);
		if (tell && seeds.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.ak_garden.no_seeds").withStyle(ChatFormatting.YELLOW));
		}
		into.addAll(got);
		return true;
	}

	/** 実りの作物から出るもの：取れる作物（咲いた時の収量）と、品種の種（受粉していれば。母の適合度で決まる数に足す、5.8）。 */
	public static List<ItemStack> harvestDrops(ServerLevel level, BlockPos pos, BlockState state, BreedFlowerBlockEntity crop) {
		if (!(state.getBlock() instanceof BreedCropBlock block)) return List.of();
		List<ItemStack> out = new ArrayList<>();
		int count = CropYield.produce(block.yields, state.getValue(SIZE).size());
		while (count > 0) {
			ItemStack stack = new ItemStack(block.produce);
			int n = Math.min(count, stack.getMaxStackSize());
			stack.setCount(n);
			out.add(stack);
			count -= n;
		}
		int extra = CropYield.extraSeeds(state.getValue(PICOTEE) ? Pattern.PICOTEE : Pattern.PLAIN);
		out.addAll(FlowerActions.seedsOf(block, crop, level, pos, extra));
		return out;
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		Strain strain = strain();
		return strain == null ? ItemStack.EMPTY : new ItemStack(strain.seeds());
	}
}
