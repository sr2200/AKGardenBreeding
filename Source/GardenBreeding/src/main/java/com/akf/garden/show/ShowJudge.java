package com.akf.garden.show;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.DisplayStandBlockEntity;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.breeding.FlowerFitness;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.goal.GoalDistance;
import com.akf.garden.core.show.ShowScoring;
import com.akf.garden.data.GardenColors;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.data.ShowThemes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 品評会の点数のもとを、世界から集める（設計書 7.3）。点数の計算そのものは {@link ShowScoring}（{@code core/}）。サーバーでだけ呼ぶ。
 */
public final class ShowJudge {
	private ShowJudge() {
	}

	/** 鉢植え台の株の点のもと（株が無ければ {@code null}）。 */
	public static ShowScoring.Plant plantOf(GenomeData genome) {
		if (genome == null) return null;
		int fitness = genome.lastBloom() == null ? 0 : genome.lastBloom().fitness();
		return new ShowScoring.Plant(Phenotype.of(genome.genome()), genome.genome().isAppearancePure(), genome.visibleGeneration(), fitness,
				genome.isRegistered());
	}

	/** 一株の部の点数。台に株が無ければ -1。 */
	public static int single(DisplayStandBlockEntity stand) {
		ShowScoring.Plant p = plantOf(stand.genome());
		return p == null ? -1 : ShowScoring.single(p);
	}

	/** お題の部の点数。台に株が無いか、お題が無ければ -1。 */
	public static int theme(DisplayStandBlockEntity stand, ShowThemes.Theme theme) {
		GenomeData genome = stand.genome();
		if (genome == null || theme == null) return -1;
		int closeness = GoalDistance.closeness(theme.goal(), genome.genome(), GardenColors.get());
		int fitness = genome.lastBloom() == null ? 0 : genome.lastBloom().fitness();
		boolean landOk = theme.biome() == null || genome.lastBloom() != null && theme.biome().equals(genome.lastBloom().biome());
		return ShowScoring.theme(closeness, fitness, landOk);
	}

	/**
	 * 庭の部の点数（設計書 7.2・7.3）：看板の周り（横に {@link GardenRules#SHOW_GARDEN_RADIUS}、縦に {@link GardenRules#SHOW_GARDEN_HEIGHT}）の、
	 * 持ち主の花。ほかの看板の方が近い花は数えない。咲いている花が無ければ -1。
	 *
	 * @param others ほかの人の今の看板（同じ次元のもの）
	 */
	public static int garden(ServerLevel level, BlockPos sign, UUID owner, List<BlockPos> others) {
		int r = GardenRules.SHOW_GARDEN_RADIUS, h = GardenRules.SHOW_GARDEN_HEIGHT;
		List<ShowScoring.GardenFlower> blooms = new ArrayList<>();
		int withered = 0;
		for (BlockPos p : BlockPos.betweenClosed(sign.offset(-r, -h, -r), sign.offset(r, h, r))) {
			BlockState state = level.getBlockState(p);
			// 品種の作物は 0.1 では品評会に出さない（設計書 5.8）
			if (!(state.getBlock() instanceof BreedFlowerBlock block) || block instanceof com.akf.garden.block.BreedCropBlock) continue;
			if (!(level.getBlockEntity(p) instanceof BreedFlowerBlockEntity flower) || !owner.equals(flower.owner())) continue;
			if (closerToOther(p, sign, others)) continue;
			FlowerStage stage = state.getValue(BreedFlowerBlock.STAGE);
			if (stage == FlowerStage.WITHERED) {
				withered++;
				continue;
			}
			if (stage != FlowerStage.BLOOM && stage != FlowerStage.SEED) continue;
			GenomeData genome = flower.genome();
			if (genome == null) continue;
			Phenotype look = Phenotype.of(genome.genome()).withSize(state.getValue(BreedFlowerBlock.SIZE).size());
			VarietyKey key = VarietyKey.of(block.strainId(), look, GardenColors.get());
			NamedVarieties.Named named = NamedVarieties.nameFor(key);
			int fitness = FlowerFitness.of(level, p.immutable(), flower).value();
			boolean land = genome.lastBloom() != null && genome.lastBloom().isLandVariety(GardenRules.LAND);
			blooms.add(new ShowScoring.GardenFlower(key.toString(), key.color(), fitness, genome.genome().isAppearancePure(),
					named == null ? null : named.id().toString(), land));
		}
		if (blooms.isEmpty()) return -1;
		return ShowScoring.garden(blooms, withered, GardenColors.get());
	}

	private static boolean closerToOther(BlockPos flower, BlockPos sign, List<BlockPos> others) {
		double mine = flower.distSqr(sign);
		for (BlockPos o : others) if (!o.equals(sign) && flower.distSqr(o) < mine) return true;
		return false;
	}

	/** 花束の部の点数（設計書 7.3・5.10）。花瓶の花が 3本より少なければ -1。 */
	public static int bouquet(com.akf.garden.block.FlowerVaseBlockEntity vase) {
		com.akf.garden.component.BouquetData flowers = vase.flowers();
		if (flowers.flowers().size() < com.akf.garden.core.show.BouquetScoring.MIN_FLOWERS) return -1;
		return com.akf.garden.item.Bouquets.score(flowers);
	}

	/** 看板から {@link GardenRules#SHOW_STAND_RANGE} 以内の、花が 3本以上ある花瓶（花束の部、設計書 7.1）。 */
	public static List<com.akf.garden.block.FlowerVaseBlockEntity> vases(ServerLevel level, BlockPos sign) {
		int r = GardenRules.SHOW_STAND_RANGE;
		List<com.akf.garden.block.FlowerVaseBlockEntity> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(sign.offset(-r, -r, -r), sign.offset(r, r, r))) {
			if (p.distSqr(sign) > (double) r * r) continue;
			if (level.getBlockEntity(p) instanceof com.akf.garden.block.FlowerVaseBlockEntity vase
					&& vase.flowerCount() >= com.akf.garden.core.show.BouquetScoring.MIN_FLOWERS) out.add(vase);
		}
		return out;
	}

	/** 看板から {@link GardenRules#SHOW_STAND_RANGE} 以内の、株の置いてある鉢植え台。 */
	public static List<DisplayStandBlockEntity> stands(ServerLevel level, BlockPos sign) {
		int r = GardenRules.SHOW_STAND_RANGE;
		List<DisplayStandBlockEntity> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(sign.offset(-r, -r, -r), sign.offset(r, r, r))) {
			if (p.distSqr(sign) > (double) r * r) continue;
			if (level.getBlockEntity(p) instanceof DisplayStandBlockEntity stand && stand.genome() != null) out.add(stand);
		}
		return out;
	}
}
