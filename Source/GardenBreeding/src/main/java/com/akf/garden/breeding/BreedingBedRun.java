package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.evolve.HiddenGenerations;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.fitness.LastBloom;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.core.goal.GoalDistance;
import com.akf.garden.core.inherit.MutationRates;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.core.kinship.Kinship;
import com.akf.garden.core.kinship.Lineage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

/**
 * 育種の苗床で回している集団（設計書 4.6.2・5.1.3）。始めた時に入れた親から最初の世代を作って覚え、
 * {@link GardenRules#BED_TICKS_PER_GENERATION} ごとに1世代進める（遅れて計算する：過ぎた時間の分をまとめて進める）。
 * 最後の世代まで進んだら、点数の高い順に種を出す。
 *
 * @param strain     系統の名前
 * @param population 集団（遺伝子）
 * @param done       進んだ世代の数
 * @param target     世代の数（4 ＋ 使った腐葉土）
 * @param started    始めた時刻（ゲームの時刻）
 * @param template   種の付加情報のもと（父と母・世代・近交・家系・土地の続き。遺伝子は使わない）
 * @param fitness    入れた親の、苗床の場所での適合度の平均（種の数・変異の倍率に使う）
 * @param registered 入れた親のうち登録品種のもの（入れた順。登録番号の受け継ぎに使う。設計書 4.8.1）
 */
public record BreedingBedRun(String strain, List<Genome> population, int done, int target, long started, GenomeData template, int fitness,
							 List<GenomeData> registered) {
	public static final Codec<BreedingBedRun> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("strain").forGetter(BreedingBedRun::strain),
			GenomeData.GENOME_CODEC.listOf().fieldOf("population").forGetter(BreedingBedRun::population),
			Codec.INT.optionalFieldOf("done", 0).forGetter(BreedingBedRun::done),
			Codec.INT.fieldOf("target").forGetter(BreedingBedRun::target),
			Codec.LONG.fieldOf("started").forGetter(BreedingBedRun::started),
			GenomeData.CODEC.fieldOf("seed").forGetter(BreedingBedRun::template),
			Codec.INT.optionalFieldOf("fitness", FitnessEffect.NEUTRAL).forGetter(BreedingBedRun::fitness),
			GenomeData.CODEC.listOf().optionalFieldOf("registered", List.of()).forGetter(BreedingBedRun::registered)
	).apply(i, BreedingBedRun::new));

	public BreedingBedRun {
		if (population == null || population.isEmpty()) throw new IllegalArgumentException("population is required");
		population = List.copyOf(population);
		target = Math.max(1, target);
		done = Math.max(0, Math.min(target, done));
		fitness = Math.max(0, Math.min(100, fitness));
		registered = registered == null ? List.of() : List.copyOf(registered);
	}

	/**
	 * 始める。
	 *
	 * @param strain      系統の名前（親はみな同じ系統）
	 * @param parents     入れた親の株（2〜4株）
	 * @param mulch       使う腐葉土の数（1〜{@link GardenRules#BED_MAX_MULCH}）
	 * @param environment 苗床の場所の環境
	 * @param biome       苗床の場所のバイオーム
	 * @param now         今の時刻
	 */
	public static BreedingBedRun start(String strain, List<GenomeData> parents, int mulch, Environment environment, String biome, long now,
									   RandomGenerator random) {
		if (parents.size() < 2) throw new IllegalArgumentException("At least two parents are required");
		// いちばん血の近い組を父と母にする（設計書 4.7.2）
		int father = 0, mother = 1, closest = -1;
		for (int a = 0; a < parents.size(); a++) {
			for (int b = a + 1; b < parents.size(); b++) {
				int k = Pollination.kinship(parents.get(a), parents.get(b));
				if (k > closest) {
					closest = k;
					father = a;
					mother = b;
				}
			}
		}
		GenomeData f = parents.get(father), m = parents.get(mother);
		Ancestors ancestors = Ancestors.ofChild(Pollination.ancestorOf(strain, f), f.ancestors(), Pollination.ancestorOf(strain, m), m.ancestors());
		int inbreeding = Kinship.childInbreeding(closest, f.inbreeding(), m.inbreeding());
		List<Lineage> lineages = new ArrayList<>();
		List<Genome> genomes = new ArrayList<>();
		int visible = 0, total = 0, fitnessSum = 0;
		LandStreak streak = new LandStreak(biome, 0, 0);
		for (GenomeData p : parents) {
			lineages.add(p.lineage());
			genomes.add(Phenotype.withoutExpressedMarks(p.genome()));
			visible = Math.max(visible, p.visibleGeneration());
			total = Math.max(total, p.totalGeneration());
			fitnessSum += FlowerFitness.calculate(strain, p, environment).value();
			LastBloom bloom = p.lastBloom();
			if (bloom != null && bloom.biome().equals(biome) && bloom.streak().biome().equals(biome) && bloom.streak().visible() > streak.visible()) {
				streak = bloom.streak();
			}
		}
		int fitness = Math.round((float) fitnessSum / parents.size());
		GenomeData template = new GenomeData(GenomeData.FORMAT, genomes.getFirst(), visible + 1, total + 1, 0L, ancestors, inbreeding,
				Lineage.mix(lineages), streak, null, 0, 0);
		List<Genome> population = HiddenGenerations.firstGeneration(genomes, GardenRules.HIDDEN.population(), GardenRules.crossover(strain),
				rates(fitness), random);
		int target = GardenRules.BED_BASE_GENERATIONS + Math.max(1, Math.min(GardenRules.BED_MAX_MULCH, mulch));
		List<GenomeData> registered = new ArrayList<>();
		for (GenomeData p : parents) if (p.isRegistered()) registered.add(p);
		return new BreedingBedRun(strain, population, 0, target, now, template, fitness, registered);
	}

	private static MutationRates rates(int fitness) {
		return GardenRules.MUTATION.scaled(GardenRules.MUTATION_BOOST.multiplier(fitness, false));
	}

	/** {@code now} の時刻までに進んでいるはずの世代の数。 */
	public int due(long now) {
		long elapsed = Math.max(0, now - started);
		return (int) Math.min(target, elapsed / GardenRules.BED_TICKS_PER_GENERATION);
	}

	/** 最後の世代まで進んだか。 */
	public boolean finished() {
		return done >= target;
	}

	/** 次の世代までの進み具合（0〜100）。 */
	public int progress(long now) {
		if (finished()) return 100;
		long elapsed = Math.max(0, now - started);
		return (int) (elapsed % GardenRules.BED_TICKS_PER_GENERATION * 100 / GardenRules.BED_TICKS_PER_GENERATION);
	}

	/** 裏の世代の点数：苗床の場所での適合度（札の「強めたい」は減点しない）× 目標への近さ ÷ 100（設計書 4.6.2・4.9）。 */
	public ToIntFunction<Genome> score(Goal goal, Environment environment) {
		Goal g = goal == null ? Goal.ANY : goal;
		ToIntFunction<Genome> fit = Pollination.fitnessScore(strain, environment, template.inbreeding(), g.strengthen());
		if (g.isEmpty()) return fit;
		return genome -> fit.applyAsInt(genome) * GoalDistance.closeness(g, genome, ColorMap.DEFAULT) / 100;
	}

	/**
	 * {@code upTo} 世代目まで進めた写し（{@code upTo} は {@link #target} まで）。進まなければ自分を返す。
	 * 世代を進めるたびに、その時の札と環境で選ぶ。
	 */
	public BreedingBedRun advance(int upTo, Goal goal, Environment environment, RandomGenerator random) {
		int to = Math.min(target, upTo);
		if (to <= done) return this;
		ToIntFunction<Genome> score = score(goal, environment);
		List<Genome> pop = population;
		MutationRates rates = rates(fitness);
		for (int g = done; g < to; g++) pop = HiddenGenerations.next(pop, score, GardenRules.HIDDEN, GardenRules.crossover(strain), rates, random);
		return new BreedingBedRun(strain, pop, to, target, started, template, fitness, registered);
	}

	/** できた種（点数の高い順）：数は「親の適合度の平均で決まる種の数 ＋ 1」（設計書 5.1.3）。 */
	public List<GenomeData> seeds(Goal goal, Environment environment, RandomGenerator random) {
		int count = FitnessEffect.seedCount(fitness, 0, GardenRules.FITNESS_SEED_EFFECT, random) + 1;
		List<GenomeData> out = new ArrayList<>(count);
		for (Genome g : HiddenGenerations.best(population, score(goal, environment), count)) {
			out.add(template.withGenome(g).plusHidden(target).withRegistered(Registration.inherited(g, registered)));
		}
		return out;
	}
}
