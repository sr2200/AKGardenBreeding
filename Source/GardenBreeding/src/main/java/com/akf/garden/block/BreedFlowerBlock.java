package com.akf.garden.block;

import com.akf.garden.breeding.FlowerClock;
import com.akf.garden.breeding.FlowerFitness;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.breeding.NaturalCrossing;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.core.fitness.Lifespan;
import com.akf.garden.registry.ModItems;
import com.akf.garden.registry.ModStrains;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * 品種の花（設計書 5.1、系統ごとに1つ）。遺伝子と持ち主はブロックエンティティに持ち、色は着色で出す。
 * ブロックステートは育つ段階と、モデルを選ぶための見た目（大きさ・八重・覆輪）。見た目は植えた時に遺伝子から決める。
 * 花壇の土の上にだけ植わる。
 */
public class BreedFlowerBlock extends VegetationBlock implements EntityBlock {
	public static final EnumProperty<FlowerStage> STAGE = EnumProperty.create("stage", FlowerStage.class);
	public static final EnumProperty<FlowerSize> SIZE = EnumProperty.create("size", FlowerSize.class);
	public static final BooleanProperty DOUBLE = BooleanProperty.create("double");
	public static final BooleanProperty PICOTEE = BooleanProperty.create("picotee");
	/** 光る花びら（Lu）を持つか（設計書 5.4）。明るさだけに使い、モデルは選ばない。 */
	public static final BooleanProperty GLOW = BooleanProperty.create("glow");
	/** 光る花びらの明るさ。 */
	public static final int GLOW_LIGHT = 7;

	private static final VoxelShape SPROUT_SHAPE = Block.box(5, 0, 5, 11, 6, 11);
	private static final VoxelShape BUD_SHAPE = Block.box(5, 0, 5, 11, 11, 11);
	private static final VoxelShape BLOOM_SHAPE = Block.box(4, 0, 4, 12, 14, 12);

	private final String strainId;

	public BreedFlowerBlock(String strainId, Properties properties) {
		super(properties);
		this.strainId = strainId;
		registerDefaultState(defaultBlockState().setValue(STAGE, FlowerStage.BUD).setValue(SIZE, FlowerSize.MEDIUM)
				.setValue(DOUBLE, false).setValue(PICOTEE, false).setValue(GLOW, false));
	}

	public String strainId() {
		return strainId;
	}

	public Strain strain() {
		return ModStrains.byId(strainId);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE, SIZE, DOUBLE, PICOTEE, GLOW);
	}

	/** その遺伝子と段の時のブロックステート。 */
	public BlockState stateFor(GenomeData genome, FlowerStage stage) {
		Phenotype p = Phenotype.of(genome.genome());
		return defaultBlockState().setValue(STAGE, stage).setValue(SIZE, FlowerSize.of(p.size()))
				.setValue(DOUBLE, p.form() == Form.DOUBLE).setValue(PICOTEE, p.pattern() == Pattern.PICOTEE).setValue(GLOW, p.special().glow());
	}

	/** 明るさ：光る花びらの花は「咲き」と「種」の段で光る。 */
	public static int lightOf(BlockState state) {
		if (!state.getValue(GLOW)) return 0;
		FlowerStage stage = state.getValue(STAGE);
		return stage == FlowerStage.BLOOM || stage == FlowerStage.SEED ? GLOW_LIGHT : 0;
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return state.getBlock() instanceof FlowerbedSoilBlock;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos below = pos.below();
		return mayPlaceOn(level.getBlockState(below), level, below);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(STAGE)) {
			case SPROUT -> SPROUT_SHAPE;
			case BUD, WITHERED -> BUD_SHAPE;
			default -> BLOOM_SHAPE;
		};
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BreedFlowerBlockEntity(pos, state);
	}

	/**
	 * 芽・つぼみは育ち、受粉した「咲き」は「種」になり、受粉していない「咲き」は自然な掛け合わせをする。「枯れ」は日数が過ぎると芽に替わる。
	 * ブロックステートごとに覚えられるので、設定（{@link GardenRules#REGROW_DAYS}）では変えず、{@link #randomTick} の中で見る。
	 */
	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(STAGE) != FlowerStage.SEED;
	}

	/**
	 * ランダムティック（設計書 4.5.3・5.1.1・5.6）：
	 * <ol>
	 *   <li>「枯れ」は、枯れてから日数が過ぎていれば、無くなって落ちた種から芽が出る</li>
	 *   <li>とても合わない花（適合度 20 未満）は、まれに枯れる</li>
	 *   <li>咲いたことのある花は寿命を数え、届いたら枯れる（作物は無い）</li>
	 *   <li>受粉していない「咲き」は、自然な掛け合わせを試す</li>
	 *   <li>ほかは、適合度と腐葉土で決まる確率で1段進む（受粉した「咲き」は「種」に）</li>
	 * </ol>
	 */
	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return;
		// ここまでの育ちは見た（離れている間の育ちは、ここから数える。設計書 5.1.6）
		flower.setGrownAt(FlowerClock.now(level));
		FlowerStage stage = state.getValue(STAGE);
		if (stage == FlowerStage.WITHERED) {
			NaturalCrossing.onWitheredTick(level, pos, random);
			return;
		}
		if (flower.genome() == null) return;
		Fitness fitness = FlowerFitness.of(level, pos, flower);
		// お気に入りの株は、とても合わない所でも枯れない（設計書 5.1.7）
		if (GardenRules.WITHER && !flower.isFavorite() && fitness.value() < 20 && random.nextInt(GardenRules.WITHER_ONE_IN) == 0) {
			FlowerActions.wither(level, pos);
			return;
		}
		if (agesOut(level, flower, stage, random)) {
			FlowerActions.wither(level, pos);
			return;
		}
		if (stage == FlowerStage.BLOOM && flower.pollen() == null) {
			onUnpollinatedBloom(level, pos, random, fitness);
			return;
		}
		if (random.nextDouble() >= growthChance(level, pos, fitness)) return;
		if (stage.isGrowing()) {
			FlowerActions.grow(level, pos);
		} else if (stage == FlowerStage.BLOOM) {
			FlowerActions.ripen(level, pos);
		}
	}

	/**
	 * 寿命（設計書 5.1.1）：咲いたことのある花は、ランダムティックを受けるたびに1つ数え、寿命に届いたら {@code true}。
	 * 咲いてから数え始める（前の版で咲いた花は、ここで初めて「咲き」を見た時から）。お気に入りの株は数えない。作物は寿命が無い。
	 * 寿命は花ごとに ±1.5日ばらつく（数え始めた時にずれを決める。前の版の花は、ここで初めて見た時に決める）。
	 */
	protected boolean agesOut(ServerLevel level, BreedFlowerBlockEntity flower, FlowerStage stage, RandomSource random) {
		if (GardenRules.LIFESPAN_DAYS <= 0 || flower.isFavorite()) return false;
		int age = flower.bloomAge();
		if (age < 0) {
			if (stage != FlowerStage.BLOOM) return false;
			age = 0;
		}
		age++;
		flower.setBloomAge(age);
		if (flower.lifespanShift() == BreedFlowerBlockEntity.NO_SHIFT) {
			flower.setLifespanShift(random.nextIntBetweenInclusive(-Lifespan.SHIFT_RANGE, Lifespan.SHIFT_RANGE));
		}
		int limit = lifespanRolls(level, flower);
		return Lifespan.reached(age, limit);
	}

	/** この花の寿命に当たるランダムティックの数（ずれを含む。0 なら寿命なし）。 */
	public static int lifespanRolls(ServerLevel level, BreedFlowerBlockEntity flower) {
		int shift = flower.lifespanShift() == BreedFlowerBlockEntity.NO_SHIFT ? 0 : flower.lifespanShift();
		return Lifespan.rolls(GardenRules.LIFESPAN_DAYS, shift, level.getGameRules().get(GameRules.RANDOM_TICK_SPEED));
	}

	/** 受粉していない「咲き」にランダムティックが来た時：花は自然な掛け合わせを試す（設計書 5.6）。品種の作物は花粉を受ける（5.8）。 */
	protected void onUnpollinatedBloom(ServerLevel level, BlockPos pos, RandomSource random, Fitness fitness) {
		NaturalCrossing.onRandomTick(level, pos, random);
	}

	/**
	 * ランダムティック1回で1段育つ確率：育つ速さ × 適合度 × 腐葉土（設計書 4.5.3）。品種の作物の早生はさらに × 1.5（設計書 5.8）。
	 * 離れている間の育ち（5.1.6）も同じ確率を使う。
	 */
	public static double growthChance(ServerLevel level, BlockPos pos, Fitness fitness) {
		BlockState state = level.getBlockState(pos);
		double early = state.getBlock() instanceof BreedCropBlock && state.hasProperty(DOUBLE) && state.getValue(DOUBLE) ? com.akf.garden.core.appearance.CropYield.EARLY_GROWTH : 1;
		return FitnessEffect.growthMultiplier(fitness.value(), GardenRules.FITNESS_GROWTH_EFFECT)
				* FlowerbedSoilBlock.growthMultiplier(level.getBlockState(pos.below())) * early / GardenRules.GROWTH_ONE_IN;
	}

	/**
	 * 「種」の段で右クリックすると種が取れ、花は「咲き」に戻る（設計書 5.1.1）。しゃがんで素手なら、周り（横 1・縦 上下1）の
	 * 「種」の段の花からまとめて取る（ほかの人の花を守る設定で取れない花は飛ばす）。
	 */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(STAGE) != FlowerStage.SEED) return InteractionResult.PASS;
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			List<ItemStack> seeds = new ArrayList<>();
			boolean together = player.isSecondaryUseActive() && player.getMainHandItem().isEmpty();
			if (!together) {
				if (!FlowerActions.pickSeeds(serverPlayer, serverLevel, pos, seeds, true)) return InteractionResult.FAIL;
			} else {
				int picked = 0;
				for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
					if (FlowerActions.pickSeeds(serverPlayer, serverLevel, p.immutable(), seeds, p.equals(pos))) picked++;
				}
				if (picked == 0) return InteractionResult.FAIL;
			}
			if (seeds.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.ak_garden.no_seeds").withStyle(ChatFormatting.YELLOW));
			}
			for (ItemStack seed : seeds) FlowerActions.give(player, seed, level, pos);
			FlowerActions.playHarvestSound(level, pos);
		}
		return InteractionResult.SUCCESS;
	}

	/** 「咲き」の段でハサミを使うと切り花が取れる（設計書 5.1.1）。腐葉土を使うと、下の花壇の土にまく。 */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.MULCH)) {
			return FlowerbedSoilBlock.spreadMulch(level, pos.below(), player, stack) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		if (stack.is(ModItems.SPORT_FERTILIZER)) {
			return FlowerbedSoilBlock.spreadFertilizer(level, pos.below(), player, stack) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		if (stack.is(Items.NAME_TAG)) {
			// 名札でお気に入りの株にする（設計書 5.1.7）
			if (level instanceof ServerLevel serverLevel) {
				return FlowerActions.nameFavorite(serverLevel, pos, player, stack) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
			}
			return InteractionResult.SUCCESS;
		}
		if (!stack.is(Items.SHEARS) || state.getValue(STAGE) != FlowerStage.BLOOM) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel serverLevel) {
			if (!FlowerActions.mayTouch(player, level, pos)) return InteractionResult.FAIL;
			ItemStack cut = FlowerActions.cut(serverLevel, pos);
			if (cut.isEmpty()) return InteractionResult.FAIL;
			FlowerActions.give(player, cut, level, pos);
			stack.hurtAndBreak(1, player, hand);
			level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.0f, 1.2f);
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * 手で壊した時も、遺伝子はそのまま株（芽なら種）として落ちる。「種」の段なら、できていた種も落ちる。枯れた花は腐葉土。
	 * お気に入りの株は、名前を付けて落とす（設計書 5.1.7）。
	 */
	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
		List<ItemStack> drops = new ArrayList<>();
		if (be instanceof BreedFlowerBlockEntity flower) {
			ItemStack drop = FlowerActions.itemFor(this, state, flower.genome(), flower.favorite());
			if (!drop.isEmpty()) drops.add(drop);
			if (state.getValue(STAGE) == FlowerStage.SEED) {
				drops.addAll(FlowerActions.seedsOf(this, flower, params.getLevel(), BlockPos.containing(params.getParameter(LootContextParams.ORIGIN))));
			}
		}
		return drops;
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		if (level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower && state.getValue(STAGE).isAlive()) {
			ItemStack item = FlowerActions.itemFor(this, state.setValue(STAGE, FlowerStage.BUD), flower.genome());
			if (!item.isEmpty()) return item;
		}
		Strain strain = strain();
		return strain == null ? ItemStack.EMPTY : new ItemStack(strain.plant());
	}
}
