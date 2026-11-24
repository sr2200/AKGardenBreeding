package com.akf.garden.block;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.strain.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * 品種の花への操作（植える・育つ・切る・掘る）。ブロック・アイテム・コマンド・自動テストから同じ処理を呼ぶ。サーバーでだけ呼ぶ。
 */
public final class FlowerActions {
	private FlowerActions() {
	}

	/** その場所に植えられるか（下が花壇の土で、その場所が空いている）。 */
	public static boolean canPlant(Level level, BlockPos pos) {
		BlockState here = level.getBlockState(pos);
		return (here.isAir() || here.canBeReplaced()) && level.getBlockState(pos.below()).getBlock() instanceof FlowerbedSoilBlock;
	}

	/** 植える。株は「つぼみ」、種は「芽」から。植えられない時は {@code false}。 */
	public static boolean plant(ServerLevel level, BlockPos pos, BreedFlowerBlock block, GenomeData genome, FlowerStage stage, UUID owner) {
		if (!canPlant(level, pos)) return false;
		level.setBlock(pos, block.stateFor(genome, stage), Block.UPDATE_ALL);
		if (level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) {
			flower.setData(genome, owner);
			return true;
		}
		return false;
	}

	/** 育つ段を1つ進める（芽 → つぼみ → 咲き）。 */
	public static void grow(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock)) return;
		FlowerStage stage = state.getValue(BreedFlowerBlock.STAGE);
		if (!stage.isGrowing()) return;
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, stage.next()), Block.UPDATE_CLIENTS);
	}

	/** 「咲き」の花を切る：切り花を返し、花は「つぼみ」に戻る。切れない時は空。 */
	public static ItemStack cut(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) {
			return ItemStack.EMPTY;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return ItemStack.EMPTY;
		ItemStack cut = cutFlower(block.strainId(), flower.genome());
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.BUD), Block.UPDATE_CLIENTS);
		return cut;
	}

	/** 掘る：その花そのもの（同じ遺伝子）を株として返し（芽なら種）、ブロックを消す。掘れない時は空。 */
	public static ItemStack dig(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block)) return ItemStack.EMPTY;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return ItemStack.EMPTY;
		ItemStack item = itemFor(block, state, flower.genome());
		level.removeBlock(pos, false);
		return item;
	}

	/** その花を株・種のアイテムにしたもの（芽なら種、ほかは株）。 */
	public static ItemStack itemFor(BreedFlowerBlock block, BlockState state, GenomeData genome) {
		Strain strain = block.strain();
		if (strain == null || genome == null) return ItemStack.EMPTY;
		ItemStack stack = new ItemStack(state.getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT ? strain.seeds() : strain.plant());
		stack.set(ModDataComponents.GENOME, genome);
		return stack;
	}

	/** 切り花：見た目のキーだけを持つ（設計書 5.2）。 */
	public static ItemStack cutFlower(String strainId, GenomeData genome) {
		ItemStack stack = new ItemStack(ModItems.CUT_FLOWER);
		stack.set(ModDataComponents.VARIETY, VarietyKey.of(strainId, Phenotype.of(genome.genome()), ColorMap.DEFAULT).toString());
		return stack;
	}

	/** 手に入れる：持ち物に入らなければ足もとに落とす。 */
	public static void give(Player player, ItemStack stack, Level level, BlockPos pos) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) Block.popResource(level, pos, stack);
	}
}
