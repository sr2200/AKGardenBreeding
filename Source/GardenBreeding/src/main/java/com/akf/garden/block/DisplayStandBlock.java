package com.akf.garden.block;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 鉢植え台（設計書 7.5）：株を1つ置いて飾る。品評会の一株の部・お題の部に出す。株を持って右クリックで置き、何も持たずに右クリックで取り出す。
 * 置いた株は咲いた姿で見える（系統・八重・覆輪をブロックステートに持ち、色は着色）。光る花びらなら光る。
 */
public class DisplayStandBlock extends BaseEntityBlock {
	/** 台に置いた株の系統（{@code none} は空）。 */
	public enum Shown implements StringRepresentable {
		NONE("none"), TULIP("tulip"), DAISY("daisy"), BELL("bell"), ROSE("rose"),
		TORCHFLOWER("torchflower"), PITCHER("pitcher"), EYEBLOSSOM("eyeblossom"), CACTUS("cactus");

		private final String id;

		Shown(String id) {
			this.id = id;
		}

		@Override
		public String getSerializedName() {
			return id;
		}

		public static Shown of(String strain) {
			for (Shown s : values()) if (s.id.equals(strain)) return s;
			return NONE;
		}
	}

	public static final EnumProperty<Shown> SHOWN = EnumProperty.create("shown", Shown.class);
	public static final BooleanProperty DOUBLE = BreedFlowerBlock.DOUBLE;
	public static final BooleanProperty PICOTEE = BreedFlowerBlock.PICOTEE;
	public static final BooleanProperty GLOW = BreedFlowerBlock.GLOW;

	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 10, 13);

	public DisplayStandBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(SHOWN, Shown.NONE).setValue(DOUBLE, false).setValue(PICOTEE, false).setValue(GLOW, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SHOWN, DOUBLE, PICOTEE, GLOW);
	}

	/** 光る花びらの株を置いた時の明るさ。 */
	public static int lightOf(BlockState state) {
		return state.getValue(GLOW) ? BreedFlowerBlock.GLOW_LIGHT : 0;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DisplayStandBlockEntity(pos, state);
	}

	/** 株を持って右クリック：台が空なら置く。 */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(stack.getItem() instanceof GenomeItem item) || item.isSeed() || stack.get(ModDataComponents.GENOME) == null) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!(level.getBlockEntity(pos) instanceof DisplayStandBlockEntity stand) || !stand.plant().isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel serverLevel) {
			place(serverLevel, pos, stack.copyWithCount(1));
			if (!player.hasInfiniteMaterials()) stack.shrink(1);
			level.playSound(null, pos, SoundEvents.CROP_PLANTED.value(), SoundSource.BLOCKS, 1.0f, 1.0f);
		}
		return InteractionResult.SUCCESS;
	}

	/** 何も持たずに右クリック：株を取り出す。 */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof DisplayStandBlockEntity stand) || stand.plant().isEmpty()) return InteractionResult.PASS;
		if (level instanceof ServerLevel serverLevel) {
			ItemStack plant = stand.plant().copy();
			place(serverLevel, pos, ItemStack.EMPTY);
			FlowerActions.give(player, plant, level, pos);
			SoundEvents.ROOTED_DIRT.breakSound().ifPresent(s -> level.playSound(null, pos, s.value(), SoundSource.BLOCKS, 1.0f, 1.0f));
		}
		return InteractionResult.SUCCESS;
	}

	/** 台に株を置く（空なら取り除く）。ブロックステートを見た目に合わせる。 */
	public static void place(ServerLevel level, BlockPos pos, ItemStack plant) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof DisplayStandBlock) || !(level.getBlockEntity(pos) instanceof DisplayStandBlockEntity stand)) return;
		GenomeData genome = plant.isEmpty() ? null : plant.get(ModDataComponents.GENOME);
		BlockState next = state.setValue(SHOWN, Shown.NONE).setValue(DOUBLE, false).setValue(PICOTEE, false).setValue(GLOW, false);
		if (genome != null && plant.getItem() instanceof GenomeItem item) {
			Phenotype p = Phenotype.of(genome.genome());
			next = next.setValue(SHOWN, Shown.of(item.block().strainId())).setValue(DOUBLE, p.form() == Form.DOUBLE)
					.setValue(PICOTEE, p.pattern() == Pattern.PICOTEE).setValue(GLOW, p.special().glow());
		}
		// ブロックエンティティを消さないように、先に中身を入れてからブロックステートを変える
		stand.setPlant(plant);
		level.setBlock(pos, next, Block.UPDATE_ALL);
	}
}
