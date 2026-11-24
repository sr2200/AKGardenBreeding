package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.inherit.Breeding;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.akf.garden.core.inherit.MutationRates;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 受粉で種を作る（設計書 4.3・4.4・5.5）。受粉の筆の裏の世代は 0 なので、父と母から1回ずつ掛け合わせる。
 * 交叉・突然変異の確率は既定の値（設定にするのは段階10）。種の数は母の適合度で決まる（適合度は段階4。それまでは「合う」の値）。
 */
public final class Pollination {
	private Pollination() {
	}

	/**
	 * 種の遺伝子を作る。
	 *
	 * @param strain        系統の名前（先祖の見た目のキーに使う）
	 * @param father        父（花粉を出した花）
	 * @param mother        母（花粉を受けた花）
	 * @param motherFitness 母の適合度（0〜100）
	 */
	public static List<GenomeData> seeds(String strain, GenomeData father, GenomeData mother, int motherFitness, RandomGenerator random) {
		int count = FitnessEffect.seedCount(motherFitness, random);
		// 変わり咲きとして咲いた親からは、見た目に出た所の変異の印を外して渡す（設計書 4.4.1）
		Genome fatherGenome = Phenotype.withoutExpressedMarks(father.genome());
		Genome motherGenome = Phenotype.withoutExpressedMarks(mother.genome());
		Ancestors ancestors = Ancestors.ofChild(ancestorOf(strain, father), father.ancestors(), ancestorOf(strain, mother), mother.ancestors());
		int visible = Math.max(father.visibleGeneration(), mother.visibleGeneration()) + 1;
		int total = Math.max(father.totalGeneration(), mother.totalGeneration()) + 1;
		List<GenomeData> out = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			Genome child = Breeding.child(fatherGenome, motherGenome, CrossoverSettings.DEFAULT, MutationRates.DEFAULT, random);
			out.add(new GenomeData(GenomeData.FORMAT, child, visible, total, 0L, ancestors));
		}
		return out;
	}

	/** 先祖の記録にする1株（株の番号・見た目のキー・変わり咲きか）。 */
	public static Ancestor ancestorOf(String strain, GenomeData plant) {
		Genome genome = plant.genome();
		String variety = VarietyKey.of(strain, Phenotype.of(genome), ColorMap.DEFAULT).toString();
		return new Ancestor(plant.plantId(), variety, Phenotype.isSport(genome));
	}
}
