package com.akf.garden.block;

import com.akf.garden.core.show.BouquetScoring;
import com.akf.garden.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 花瓶（設計書 5.10）：切り花を5本まで、か花束を1つ挿して飾る。切り花・花束を持って右クリックで挿し、素手で右クリックで最後に挿したものを取り出す。
 * 花の頭の数をブロックステート {@code flowers} に持ち、頭の色は着色（tintindex 0〜4）。品評会の花束の部に出す（設計書 7.1）。
 */
public class FlowerVaseBlock extends BaseEntityBlock {
	public static final IntegerProperty FLOWERS = IntegerProperty.create("flowers", 0, BouquetScoring.MAX_FLOWERS);
	private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 10, 11);

	public FlowerVaseBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(FLOWERS, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FLOWERS);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FlowerVaseBlockEntity(pos, state);
	}

	/** 切り花か花束を持って右クリック：挿せれば1つ挿す。 */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(ModItems.CUT_FLOWER) && !stack.is(ModItems.BOUQUET)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(level.getBlockEntity(pos) instanceof FlowerVaseBlockEntity vase) || !vase.canAdd(stack)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel serverLevel) {
			vase.add(stack);
			if (!player.hasInfiniteMaterials()) stack.shrink(1);
			sync(serverLevel, pos, vase);
			level.playSound(null, pos, SoundEvents.CROP_PLANTED.value(), SoundSource.BLOCKS, 1.0f, 1.3f);
		}
		return InteractionResult.SUCCESS;
	}

	/** 素手で右クリック：最後に挿したものを取り出す。 */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof FlowerVaseBlockEntity vase) || vase.items().isEmpty()) return InteractionResult.PASS;
		if (level instanceof ServerLevel serverLevel) {
			ItemStack out = vase.takeLast();
			sync(serverLevel, pos, vase);
			if (!out.isEmpty()) FlowerActions.give(player, out, level, pos);
			level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
		}
		return InteractionResult.SUCCESS;
	}

	/** ブロックステートの花の数を中身に合わせる。 */
	public static void sync(ServerLevel level, BlockPos pos, FlowerVaseBlockEntity vase) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof FlowerVaseBlock)) return;
		int count = Math.min(BouquetScoring.MAX_FLOWERS, vase.flowerCount());
		if (state.getValue(FLOWERS) != count) level.setBlock(pos, state.setValue(FLOWERS, count), Block.UPDATE_ALL);
	}
}
