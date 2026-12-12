package com.akf.garden.breeding;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.block.FlowerbedSoilBlock;
import com.akf.garden.block.NoCrossTagBlock;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.evolve.FitnessSelection;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.env.EnvironmentReader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * 自然な掛け合わせ（設計書 5.6）：咲いている花（母）にランダムティックが来た時、同じ系統の咲いている花が近くにあると、
 * まれに種ができる。父は近くの花から、適合度に応じた重みで選ぶ（設計書 4.5.5）。種はアイテムにならず、近くの空いた
 * 花壇の土に植わって「芽」から育つ（持ち主は母の持ち主）。ミツバチが近くにいると起きやすい。
 * 裏の世代は {@link GardenRules#NATURAL_HIDDEN_GENERATIONS}（母の場所の適合度で選ぶ。設計書 4.6.2）。
 * <p>
 * 枯れた花が日数のあとで無くなり、落ちた種から芽が出る（設計書 5.1.1）のも、父の選び方が同じなのでここでする。
 * 掛け合わせない札（{@link NoCrossTagBlock}）の周りの花は、母にも父にもならない（設計書 5.6）。
 */
public final class NaturalCrossing {
	private NaturalCrossing() {
	}

	/** ランダムティックが来た時に呼ぶ。確率の抽選もここでする。種が植わったら {@code true}。 */
	public static boolean onRandomTick(ServerLevel level, BlockPos pos, RandomSource random) {
		if (!GardenRules.NATURAL_CROSSING) return false;
		int roll = random.nextInt(GardenRules.NATURAL_ONE_IN);
		if (roll >= GardenRules.NATURAL_BEE_BOOST) return false;
		if (roll > 0 && !beesNearby(level, pos)) return false;
		return cross(level, pos, Randoms.of(random));
	}

	/** 抽選なしで、自然な掛け合わせを1回試す（確かめ用）。種が植わったら {@code true}。 */
	public static boolean cross(ServerLevel level, BlockPos pos, RandomGenerator random) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) return false;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity mother) || mother.genome() == null || mother.pollen() != null) {
			return false;
		}
		List<BlockPos> tags = NoCrossTagBlock.tagsAround(level, pos);
		if (NoCrossTagBlock.guarded(pos, tags)) return false;
		List<BlockPos> soils = emptySoils(level, pos);
		if (soils.isEmpty()) return false;
		List<Candidate> fathers = fathers(level, pos, block, tags);
		if (fathers.isEmpty()) return false;
		Candidate father = FitnessSelection.pick(fathers, Candidate::fitness, GardenRules.NATURAL_SELECTION, random);
		return plantSeeds(level, pos, block, mother, father.genome, soils, random);
	}

	/**
	 * 父を決めて掛け合わせる（ミツバチの受粉、設計書 5.9）：母（{@code pos} の咲いた花）の近くの空いた花壇の土に、{@code father} との種を植える。
	 * 母が咲いていない・受粉している・掛け合わせない札の周り・空いた土が無い時は何もしない。種が植わったら {@code true}。
	 */
	public static boolean crossWith(ServerLevel level, BlockPos pos, GenomeData father, RandomGenerator random) {
		BlockState state = level.getBlockState(pos);
		if (father == null || !(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) {
			return false;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity mother) || mother.genome() == null || mother.pollen() != null) {
			return false;
		}
		if (NoCrossTagBlock.guarded(pos, NoCrossTagBlock.tagsAround(level, pos))) return false;
		List<BlockPos> soils = emptySoils(level, pos);
		if (soils.isEmpty()) return false;
		return plantSeeds(level, pos, block, mother, father, soils, random);
	}

	/** 母と父の種を、空いた花壇の土に植える。1つでも植わったら、肥料を使い、母が種を1回付けたと数えて {@code true}。 */
	private static boolean plantSeeds(ServerLevel level, BlockPos pos, BreedFlowerBlock block, BreedFlowerBlockEntity mother, GenomeData father,
									  List<BlockPos> soils, RandomGenerator random) {
		Fitness motherFitness = FlowerFitness.of(level, pos, mother);
		List<GenomeData> seeds = Pollination.seeds(block.strainId(), father, mother.genome(), motherFitness.value(),
				EnvironmentReader.biomeId(level, pos), GardenRules.NATURAL_HIDDEN_GENERATIONS, EnvironmentReader.read(level, pos),
				FlowerbedSoilBlock.isFertilized(level.getBlockState(pos.below())), random);
		if (seeds.isEmpty()) return false;
		shuffle(soils, random);
		int planted = 0;
		for (int i = 0; i < seeds.size() && i < soils.size(); i++) {
			if (FlowerActions.plant(level, soils.get(i), block, seeds.get(i), FlowerStage.SPROUT, mother.owner())) {
				planted++;
				BlockPos p = soils.get(i);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.0);
			}
		}
		if (planted == 0) return false;
		FlowerbedSoilBlock.useFertilizer(level, pos.below());
		FlowerActions.addSeedRound(level, pos);
		return true;
	}

	/**
	 * 「枯れ」の花にランダムティックが来た時に呼ぶ。枯れてから {@link GardenRules#REGROW_DAYS} 日が過ぎていれば {@link #regrow} する。
	 * 枯れた時刻が分からない花（前の版で枯れた花・コマンドで置いた花）は、ここで今の時刻を覚える。芽になったか無くなったら {@code true}。
	 */
	public static boolean onWitheredTick(ServerLevel level, BlockPos pos, RandomSource random) {
		if (GardenRules.REGROW_DAYS <= 0 || !(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return false;
		long now = level.getGameTime();
		if (flower.witheredAt() < 0 || flower.witheredAt() > now) {
			flower.setWitheredAt(now);
			return false;
		}
		if (now - flower.witheredAt() < (long) GardenRules.REGROW_DAYS * DAY_TICKS) return false;
		regrow(level, pos, Randoms.of(random));
		return true;
	}

	/**
	 * 枯れた花を無くし、落ちた種から同じ場所に「芽」を出す（日数を待たない。確かめ用にも使う）。種の母は枯れた花、父は近くで咲いている
	 * 同じ系統の花（自然な掛け合わせと同じ選び方）、無ければ自家受粉。種の数が 0 なら芽は出ず、無くなるだけ。
	 * 芽が出たら {@code true}。「枯れ」の花でなければ何もしないで {@code false}。
	 */
	public static boolean regrow(ServerLevel level, BlockPos pos, RandomGenerator random) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.WITHERED) return false;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity mother)) return false;
		GenomeData motherGenome = mother.genome();
		UUID owner = mother.owner();
		List<GenomeData> seeds = List.of();
		if (motherGenome != null) {
			// 掛け合わせない札の周りの花は父にしない。枯れた花そのものが札の周りなら自家受粉（設計書 5.6）
			List<BlockPos> tags = NoCrossTagBlock.tagsAround(level, pos);
			List<Candidate> fathers = NoCrossTagBlock.guarded(pos, tags) ? List.of() : fathers(level, pos, block, tags);
			GenomeData father = fathers.isEmpty() ? motherGenome
					: FitnessSelection.pick(fathers, Candidate::fitness, GardenRules.NATURAL_SELECTION, random).genome;
			Fitness fitness = FlowerFitness.of(level, pos, mother);
			seeds = Pollination.seeds(block.strainId(), father, motherGenome, fitness.value(), EnvironmentReader.biomeId(level, pos),
					GardenRules.NATURAL_HIDDEN_GENERATIONS, EnvironmentReader.read(level, pos), false, random);
		}
		level.removeBlock(pos, false);
		if (seeds.isEmpty()) {
			level.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.0);
			return false;
		}
		if (!FlowerActions.plant(level, pos, block, seeds.get(random.nextInt(seeds.size())), FlowerStage.SPROUT, owner)) return false;
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.0);
		return true;
	}

	/** 1日のティック数。 */
	private static final long DAY_TICKS = 24000L;

	private record Candidate(BlockPos pos, GenomeData genome, int fitness) {
	}

	/**
	 * 品種の作物の「花」が受ける花粉の父（設計書 5.8）：近くで咲いている同じ作物から、自然な掛け合わせと同じ範囲・選び方で選ぶ。
	 * 自然な掛け合わせを切っている時・掛け合わせない札の周り・近くに咲いた作物が無い時は {@code null}（自家受粉になる）。
	 */
	public static GenomeData pickFather(ServerLevel level, BlockPos mother, BreedFlowerBlock block, RandomGenerator random) {
		if (!GardenRules.NATURAL_CROSSING) return null;
		List<BlockPos> tags = NoCrossTagBlock.tagsAround(level, mother);
		if (NoCrossTagBlock.guarded(mother, tags)) return null;
		List<Candidate> fathers = fathers(level, mother, block, tags);
		if (fathers.isEmpty()) return null;
		return FitnessSelection.pick(fathers, Candidate::fitness, GardenRules.NATURAL_SELECTION, random).genome();
	}

	/** 父になれる花：同じ系統で咲いている、母でない花（範囲の中）。掛け合わせない札の周りの花は入れない。 */
	private static List<Candidate> fathers(ServerLevel level, BlockPos mother, BreedFlowerBlock block, List<BlockPos> tags) {
		List<Candidate> out = new ArrayList<>();
		int r = GardenRules.NATURAL_RANGE;
		for (BlockPos p : BlockPos.betweenClosed(mother.offset(-r, -1, -r), mother.offset(r, 1, r))) {
			if (p.equals(mother) || NoCrossTagBlock.guarded(p, tags)) continue;
			BlockState s = level.getBlockState(p);
			if (s.getBlock() != block || s.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) continue;
			if (!(level.getBlockEntity(p) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) continue;
			BlockPos at = p.immutable();
			out.add(new Candidate(at, flower.genome(), FlowerFitness.of(level, at, flower).value()));
		}
		return out;
	}

	/** 種が植われる所：上が空いた花壇の土（範囲の中。花の場所で返す）。 */
	private static List<BlockPos> emptySoils(ServerLevel level, BlockPos mother) {
		List<BlockPos> out = new ArrayList<>();
		int r = GardenRules.NATURAL_RANGE;
		for (BlockPos p : BlockPos.betweenClosed(mother.offset(-r, -1, -r), mother.offset(r, 1, r))) {
			if (FlowerActions.canPlant(level, p)) out.add(p.immutable());
		}
		return out;
	}

	private static boolean beesNearby(ServerLevel level, BlockPos pos) {
		return !level.getEntitiesOfClass(Bee.class, new AABB(pos).inflate(GardenRules.NATURAL_BEE_RANGE)).isEmpty();
	}

	private static <T> void shuffle(List<T> list, RandomGenerator random) {
		for (int i = list.size() - 1; i > 0; i--) Collections.swap(list, i, random.nextInt(i + 1));
	}
}
