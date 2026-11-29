package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.evolve.HiddenGenerations;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.inherit.Breeding;
import com.akf.garden.core.inherit.MutationRates;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.core.kinship.Kinship;
import com.akf.garden.core.kinship.Lineage;
import com.akf.garden.data.GardenColors;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

/**
 * 掛け合わせで種を作る（設計書 4.3〜4.7・5.5・5.6）。受粉の筆も自然な掛け合わせも、ここで種の遺伝子を作る。
 *
 * <ul>
 *   <li>種の数：母の適合度（設計書 4.5.3）から、近交で弱った分（設計書 4.7.2）を引く</li>
 *   <li>変異の確率：母の適合度が低いと上がる（設計書 4.4.2）</li>
 *   <li>近交：父と母の血の近さから出す（設計書 4.7.1）</li>
 *   <li>家系：両親の半分ずつ（設計書 4.7.3）</li>
 *   <li>土地の続き：母が {@code motherBiome} で咲いていた分を足す（設計書 4.5.5）</li>
 *   <li>登録番号：見た目が同じで純系の子だけ受け継ぐ（設計書 4.8.1。{@link Registration}）</li>
 *   <li>裏の世代：受粉の筆は 0、自然な掛け合わせは {@link GardenRules#NATURAL_HIDDEN_GENERATIONS}（設計書 4.6.2）。
 *       点数は母の場所での適合度</li>
 * </ul>
 */
public final class Pollination {
	private Pollination() {
	}

	/** 裏の世代なし（受粉の筆）で種の遺伝子を作る。 */
	public static List<GenomeData> seeds(String strain, GenomeData father, GenomeData mother, int motherFitness, String motherBiome,
										 RandomGenerator random) {
		return seeds(strain, father, mother, motherFitness, motherBiome, 0, null, false, random);
	}

	public static List<GenomeData> seeds(String strain, GenomeData father, GenomeData mother, int motherFitness, String motherBiome,
										 int hidden, Environment environment, RandomGenerator random) {
		return seeds(strain, father, mother, motherFitness, motherBiome, hidden, environment, false, random);
	}

	/**
	 * 種の遺伝子を作る。
	 *
	 * @param strain        系統の名前（先祖の見た目のキーに使う）
	 * @param father        父（花粉を出した花）
	 * @param mother        母（花粉を受けた花）
	 * @param motherFitness 母の適合度（0〜100）
	 * @param motherBiome   母が咲いているバイオーム
	 * @param hidden        裏で進める世代の数（0 なら1世代だけ）
	 * @param environment   裏の世代で選ぶ時の環境（母の場所）。{@code hidden} が 0 なら使わない
	 * @param fertilized    母の土に変わり咲きの肥料が効いているか（設計書 4.4.2）
	 */
	public static List<GenomeData> seeds(String strain, GenomeData father, GenomeData mother, int motherFitness, String motherBiome,
										 int hidden, Environment environment, boolean fertilized, RandomGenerator random) {
		return seeds(strain, father, mother, motherFitness, motherBiome, hidden, environment, fertilized, 0, random);
	}

	/** 種の数に {@code extra} を足す（品種の作物の取り入れ、設計書 5.8）。 */
	public static List<GenomeData> seeds(String strain, GenomeData father, GenomeData mother, int motherFitness, String motherBiome,
										 int hidden, Environment environment, boolean fertilized, int extra, RandomGenerator random) {
		int count = FitnessEffect.seedCount(motherFitness, GardenRules.INBREEDING.seedPenalty(mother.inbreeding()),
				GardenRules.FITNESS_SEED_EFFECT, random) + Math.max(0, extra);
		List<GenomeData> out = new ArrayList<>(count);
		if (count == 0) return out;
		// 変わり咲きとして咲いた親からは、見た目に出た所の変異の印を外して渡す（設計書 4.4.1）
		Genome fatherGenome = Phenotype.withoutExpressedMarks(father.genome());
		Genome motherGenome = Phenotype.withoutExpressedMarks(mother.genome());
		Ancestors ancestors = Ancestors.ofChild(ancestorOf(strain, father), father.ancestors(), ancestorOf(strain, mother), mother.ancestors());
		int visible = Math.max(father.visibleGeneration(), mother.visibleGeneration()) + 1;
		int total = Math.max(father.totalGeneration(), mother.totalGeneration()) + 1;
		int inbreeding = Kinship.childInbreeding(kinship(father, mother), father.inbreeding(), mother.inbreeding());
		Lineage lineage = Lineage.child(father.lineage(), mother.lineage());
		LandStreak streak = LandStreak.bloomedIn(mother.landStreak(), motherBiome);
		MutationRates rates = GardenRules.MUTATION.scaled(GardenRules.MUTATION_BOOST.multiplier(motherFitness, fertilized));
		GenomeData template = new GenomeData(GenomeData.FORMAT, motherGenome, visible, total, 0L, ancestors, inbreeding, lineage, streak, null, 0, 0);
		List<Genome> children;
		if (hidden > 0 && environment != null) {
			children = HiddenGenerations.run(List.of(fatherGenome, motherGenome), hidden, count, fitnessScore(strain, environment, inbreeding, Set.of()),
					GardenRules.HIDDEN, GardenRules.crossover(strain), rates, random);
		} else {
			hidden = 0;
			children = new ArrayList<>(count);
			for (int i = 0; i < count; i++) children.add(Breeding.child(fatherGenome, motherGenome, GardenRules.crossover(strain), rates, random));
		}
		List<GenomeData> parents = List.of(mother, father);
		for (Genome child : children) {
			out.add(template.withGenome(child).plusHidden(hidden).withRegistered(Registration.inherited(child, parents)));
		}
		return out;
	}

	/** 裏の世代の点数：その環境での適合度（設計書 4.6.2）。近交は種のもの（裏の世代の中では数えない）。 */
	public static ToIntFunction<Genome> fitnessScore(String strain, Environment environment, int inbreeding, Set<Adaptation> strengthened) {
		FitnessCalculator.Weights weights = GardenRules.fitnessWeights(strain);
		return g -> FitnessCalculator.calculate(g, environment, inbreeding, weights, GardenRules.INBREEDING, strengthened).value();
	}

	/** 2株の血の近さ（0〜100、設計書 4.7.1）。 */
	public static int kinship(GenomeData a, GenomeData b) {
		return Kinship.of(a.relative(), b.relative());
	}

	/** 先祖の記録にする1株（株の番号・見た目のキー・変わり咲きか）。 */
	public static Ancestor ancestorOf(String strain, GenomeData plant) {
		Genome genome = plant.genome();
		String variety = VarietyKey.of(strain, Phenotype.of(genome), GardenColors.get()).toString();
		return new Ancestor(plant.plantId(), variety, Phenotype.isSport(genome));
	}
}
