package com.akf.garden.core.inherit;

import com.akf.garden.core.genome.ChromosomeType;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.Locus;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 交叉（設計書 4.3）：親の持つ2組を途中で切ってつなぎ直し、子に渡す1組を作る。
 *
 * <ol>
 *   <li>染色体1本ごとに、2組のどちらから始めるかを半々で決める（染色体どうしは別々に受け継がれる）</li>
 *   <li>遺伝子と遺伝子の間1つごとに、交叉の確率で切れるかを別々に決める</li>
 *   <li>始めの組の遺伝子を使い、切れた所を通るたびに、もう一方の組に乗り換える</li>
 * </ol>
 * 離れた遺伝子ほど分かれやすく、別の染色体と同じ半々に近づいていく。変異の印は遺伝子と一緒に渡る。
 */
public final class Crossover {
	private Crossover() {
	}

	/** 親 {@code parent} から子に渡す1組。 */
	public static Haplotype gamete(Genome parent, CrossoverSettings settings, RandomGenerator random) {
		Haplotype.Builder out = new Haplotype.Builder(parent.father());
		for (ChromosomeType type : ChromosomeType.values()) {
			List<Locus> loci = type.loci();
			Haplotype current = random.nextBoolean() ? parent.father() : parent.mother();
			Haplotype other = current == parent.father() ? parent.mother() : parent.father();
			for (int i = 0; i < loci.size(); i++) {
				// i 番目の前の隙間（i-1 番目と i 番目の間）で切れたら、もう一方の組に乗り換える
				if (i > 0 && random.nextDouble() < settings.gapRate()) {
					Haplotype t = current;
					current = other;
					other = t;
				}
				out.copy(current, loci.get(i));
			}
		}
		return out.build();
	}
}
