package com.akf.garden.block;

import com.akf.garden.breeding.GardenRules;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 花壇の土（設計書 5.1）。品種の花はこの上にだけ植えられる。骨粉は効かない（育つ速さは適合度と土で決まる）。
 * 仲間に湿った土・砂の混じった土があり、湿り・乾きの環境の値を変える（設計書 4.5.1）。
 * 腐葉土をまくと、上の花が {@link GardenRules#MULCH_BLOOMS} 回咲くまで、育ちが少し早くなる（{@link #MULCH}）。
 */
public class FlowerbedSoilBlock extends Block {
	/** 腐葉土の残り（咲くたびに 1 減る。0 でまいていない）。 */
	public static final IntegerProperty MULCH = IntegerProperty.create("mulch", 0, GardenRules.MULCH_BLOOMS);
	/** 変わり咲きの肥料の残り（上の花で種ができるたびに 1 減る。0 でまいていない。設計書 4.4.2）。 */
	public static final IntegerProperty FERTILIZER = IntegerProperty.create("fertilizer", 0, GardenRules.FERTILIZER_USES);

	private final Environment.Soil soil;

	public FlowerbedSoilBlock(Environment.Soil soil, Properties properties) {
		super(properties);
		this.soil = soil;
		registerDefaultState(defaultBlockState().setValue(MULCH, 0).setValue(FERTILIZER, 0));
	}

	public Environment.Soil soil() {
		return soil;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(MULCH, FERTILIZER);
	}

	/** 腐葉土・変わり咲きの肥料を手に持って右クリックすると、まく。 */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.MULCH)) return spreadMulch(level, pos, player, stack) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		if (stack.is(ModItems.SPORT_FERTILIZER)) return spreadFertilizer(level, pos, player, stack) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	/** {@code pos} の花壇の土に変わり咲きの肥料をまく（設計書 4.4.2）。もう満タンなら何もしない。 */
	public static boolean spreadFertilizer(Level level, BlockPos pos, Player player, ItemStack stack) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof FlowerbedSoilBlock) || state.getValue(FERTILIZER) >= GardenRules.FERTILIZER_USES) return false;
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.setBlock(pos, state.setValue(FERTILIZER, GardenRules.FERTILIZER_USES), Block.UPDATE_CLIENTS);
			serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.4f);
			serverLevel.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 8, 0.3, 0.05, 0.3, 0.0);
			if (player == null || !player.hasInfiniteMaterials()) stack.shrink(1);
		}
		return true;
	}

	/** その土に変わり咲きの肥料が効いているか。 */
	public static boolean isFertilized(BlockState soilState) {
		return soilState.getBlock() instanceof FlowerbedSoilBlock && soilState.getValue(FERTILIZER) > 0;
	}

	/** 上の花で種ができた時：肥料を 1 減らす。 */
	public static void useFertilizer(ServerLevel level, BlockPos soilPos) {
		BlockState state = level.getBlockState(soilPos);
		if (isFertilized(state)) level.setBlock(soilPos, state.setValue(FERTILIZER, state.getValue(FERTILIZER) - 1), Block.UPDATE_CLIENTS);
	}

	/** {@code pos} の花壇の土に腐葉土をまく。もう満タンなら何もしない。 */
	public static boolean spreadMulch(Level level, BlockPos pos, Player player, ItemStack stack) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof FlowerbedSoilBlock) || state.getValue(MULCH) >= GardenRules.MULCH_BLOOMS) return false;
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.setBlock(pos, state.setValue(MULCH, GardenRules.MULCH_BLOOMS), Block.UPDATE_CLIENTS);
			SoundEvents.ROOTED_DIRT.placeSound().ifPresent(s -> serverLevel.playSound(null, pos, s.value(), SoundSource.BLOCKS, 1.0f, 1.0f));
			serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6, 0.3, 0.05, 0.3, 0.0);
			if (player == null || !player.hasInfiniteMaterials()) stack.shrink(1);
		}
		return true;
	}

	/** 上の花が咲いた時：腐葉土を 1 減らす。 */
	public static void useMulch(ServerLevel level, BlockPos soilPos) {
		BlockState state = level.getBlockState(soilPos);
		if (state.getBlock() instanceof FlowerbedSoilBlock && state.getValue(MULCH) > 0) {
			level.setBlock(soilPos, state.setValue(MULCH, state.getValue(MULCH) - 1), Block.UPDATE_CLIENTS);
		}
	}

	/** その土で育つ速さに掛ける倍率（腐葉土）。 */
	public static double growthMultiplier(BlockState soilState) {
		return soilState.getBlock() instanceof FlowerbedSoilBlock && soilState.getValue(MULCH) > 0 ? GardenRules.MULCH_GROWTH : 1.0;
	}
}
