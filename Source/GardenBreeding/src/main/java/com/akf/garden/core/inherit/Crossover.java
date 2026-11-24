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
 *   <li>交叉の確率で、遺伝子と遺伝子の間から切る所を選ぶ（1か所か2か所）</li>
 *   <li>切る所までは始めの組、そこから先はもう一方の組の遺伝子を使う（2か所なら、2つ目でまた戻る）</li>
 * </ol>
 * 変異の印は遺伝子と一緒に渡る。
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
			int cutA = Integer.MAX_VALUE;
			int cutB = Integer.MAX_VALUE;
			int gaps = loci.size() - 1;
			if (gaps > 0 && random.nextDouble() < settings.rate()) {
				// 切る所 i は「i-1 番目と i 番目の間」（1〜gaps）。
				cutA = 1 + random.nextInt(gaps);
				if (settings.cutPoints() >= 2 && gaps >= 2) {
					int b = 1 + random.nextInt(gaps - 1);
					if (b >= cutA) b++;
					cutB = Math.max(cutA, b);
					cutA = Math.min(cutA, b);
				}
			}
			for (int i = 0; i < loci.size(); i++) {
				boolean swapped = (i >= cutA) != (i >= cutB);
				out.copy(swapped ? other : current, loci.get(i));
			}
		}
		return out.build();
	}
}
