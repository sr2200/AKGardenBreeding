package com.akf.garden.block;

import com.akf.garden.breeding.GardenRules;
import com.akf.garden.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * 掛け合わせない札（設計書 5.6）：地面に立てる小さな札。周り（自然な掛け合わせの範囲と同じ。横 {@link GardenRules#NATURAL_RANGE}・
 * 縦 上下1）の花は、自然な掛け合わせの母にも父にもならない。受粉の筆と育種の苗床は止めない。札は置いた人の方を向く。
 */
public class NoCrossTagBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 14, 11);

	public NoCrossTagBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	/** {@code center} の周り（自然な掛け合わせの範囲の2倍）にある札の場所。何度も調べる時に、先に1回だけ集める。 */
	public static List<BlockPos> tagsAround(Level level, BlockPos center) {
		List<BlockPos> out = new ArrayList<>();
		int r = GardenRules.NATURAL_RANGE * 2;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -2, -r), center.offset(r, 2, r))) {
			if (level.getBlockState(p).is(ModBlocks.NO_CROSS_TAG)) out.add(p.immutable());
		}
		return out;
	}

	/** {@code pos} の花が、{@code tags} のどれかの札の範囲（横 {@link GardenRules#NATURAL_RANGE}・縦 上下1）に入るか。 */
	public static boolean guarded(BlockPos pos, List<BlockPos> tags) {
		int r = GardenRules.NATURAL_RANGE;
		for (BlockPos t : tags) {
			if (Math.abs(t.getX() - pos.getX()) <= r && Math.abs(t.getZ() - pos.getZ()) <= r && Math.abs(t.getY() - pos.getY()) <= 1) return true;
		}
		return false;
	}
}
