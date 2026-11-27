package com.akf.garden.block;

import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.item.CutFlowerItem;
import com.akf.garden.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * 挿した切り花（設計書 5.1.5、系統ごとに1つ）：切り花を地面に挿して飾る。いつも咲いた姿で、育たない・種ができない・受粉できない。
 * ブロックエンティティに挿した切り花そのものを持ち、壊す・ハサミで抜くとそのまま戻す。
 * ブロックステートは品種の花と同じ名前の見た目（大きさ・八重・覆輪・光る花びら）で、見た目のキーから決める。
 */
public class StuckFlowerBlock extends VegetationBlock implements EntityBlock {
	public static final EnumProperty<FlowerSize> SIZE = BreedFlowerBlock.SIZE;
	public static final BooleanProperty DOUBLE = BreedFlowerBlock.DOUBLE;
	public static final BooleanProperty PICOTEE = BreedFlowerBlock.PICOTEE;
	public static final BooleanProperty GLOW = BreedFlowerBlock.GLOW;

	private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 14, 12);

	private final String strainId;

	public StuckFlowerBlock(String strainId, Properties properties) {
		super(properties);
		this.strainId = strainId;
		registerDefaultState(defaultBlockState().setValue(SIZE, FlowerSize.MEDIUM).setValue(DOUBLE, false).setValue(PICOTEE, false).setValue(GLOW, false));
	}

	public String strainId() {
		return strainId;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SIZE, DOUBLE, PICOTEE, GLOW);
	}

	/** その見た目のキーの時のブロックステート。 */
	public BlockState stateFor(VarietyKey key) {
		return defaultBlockState().setValue(SIZE, FlowerSize.of(key.size())).setValue(DOUBLE, key.form() == Form.DOUBLE)
				.setValue(PICOTEE, key.pattern() == Pattern.PICOTEE).setValue(GLOW, key.special().glow());
	}

	/** 明るさ：光る花びらなら光る。 */
	public static int lightOf(BlockState state) {
		return state.getValue(GLOW) ? BreedFlowerBlock.GLOW_LIGHT : 0;
	}

	/**
	 * 挿せる地面：地上の土（{@code #minecraft:substrate_overworld}。草ブロック・ポドゾル・菌糸・土・粗い土・泥・苔など）と花壇の土の仲間。
	 * 26.3 の {@code #minecraft:dirt} には草ブロックが入っていないので使わない。
	 */
	public static boolean isGround(BlockState state) {
		return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.getBlock() instanceof FlowerbedSoilBlock;
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return isGround(state);
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return isGround(level.getBlockState(pos.below()));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StuckFlowerBlockEntity(pos, state);
	}

	/**
	 * {@code item}（切り花1つ）を {@code pos} に挿す。挿せない時は {@code false}。
	 * ブロックエンティティを先に入れてからブロックステートを合わせる（鉢植え台と同じ）。
	 */
	public boolean stick(ServerLevel level, BlockPos pos, ItemStack item) {
		VarietyKey key = CutFlowerItem.variety(item);
		if (key == null || !key.strain().equals(strainId)) return false;
		BlockState state = stateFor(key);
		if (!state.canSurvive(level, pos)) return false;
		level.setBlock(pos, state, Block.UPDATE_ALL);
		if (level.getBlockEntity(pos) instanceof StuckFlowerBlockEntity stuck) stuck.setItem(item);
		return true;
	}

	/** ハサミで右クリック：切り花を抜いて手に入れる。 */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(Items.SHEARS)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof StuckFlowerBlockEntity stuck) {
			ItemStack item = stuck.takeItem();
			level.removeBlock(pos, false);
			if (!item.isEmpty()) FlowerActions.give(player, item, level, pos);
			level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8f, 1.4f);
		}
		return InteractionResult.SUCCESS;
	}

	/** 壊した時：挿した切り花がそのまま戻る。 */
	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
		if (be instanceof StuckFlowerBlockEntity stuck && !stuck.item().isEmpty()) return List.of(stuck.item().copy());
		return List.of();
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		if (level.getBlockEntity(pos) instanceof StuckFlowerBlockEntity stuck && !stuck.item().isEmpty()) return stuck.item().copy();
		return new ItemStack(ModItems.CUT_FLOWER);
	}
}
