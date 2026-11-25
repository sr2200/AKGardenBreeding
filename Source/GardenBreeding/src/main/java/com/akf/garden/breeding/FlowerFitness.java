package com.akf.garden.breeding;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.env.EnvironmentReader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Set;

/**
 * 品種の花の、今の場所での適合度（設計書 4.5）。環境の読み取りは少し重いので、{@link GardenRules#FITNESS_CACHE_TICKS} の間は
 * ブロックエンティティに覚えた値を使う（設計書 13.2）。
 */
public final class FlowerFitness {
	private FlowerFitness() {
	}

	/** 覚えた値を使ってよい時の適合度。 */
	public static Fitness of(ServerLevel level, BlockPos pos, BreedFlowerBlockEntity flower) {
		long now = level.getGameTime();
		Fitness cached = flower.cachedFitness(now, GardenRules.FITNESS_CACHE_TICKS);
		if (cached != null) return cached;
		return refresh(level, pos, flower);
	}

	/** 環境を読み直して出す（虫めがね・コマンドなど、今の値が要る時）。 */
	public static Fitness refresh(ServerLevel level, BlockPos pos, BreedFlowerBlockEntity flower) {
		GenomeData genome = flower.genome();
		if (genome == null) return new Fitness(FitnessEffect.NEUTRAL, List.of());
		String strain = flower.getBlockState().getBlock() instanceof BreedFlowerBlock block ? block.strainId() : null;
		Fitness fitness = calculate(strain, genome, EnvironmentReader.read(level, pos));
		flower.rememberFitness(fitness, level.getGameTime());
		return fitness;
	}

	/** その系統の重み（データパック {@code strain}）で出す。 */
	public static Fitness calculate(String strain, GenomeData genome, Environment environment) {
		return FitnessCalculator.calculate(genome.genome(), environment, genome.inbreeding(), GardenRules.fitnessWeights(strain),
				GardenRules.INBREEDING, Set.of());
	}
}
