package com.akf.garden.core.inherit;

import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.Locus;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 12.2「両親から子の色の割合が正しく出る」「交叉で近い遺伝子が一緒に受け継がれる割合」。 */
class CrossoverTest {
	private static final int N = 40_000;

	private static Genome g(String text) {
		return GenomeNotation.parseGenome(text);
	}

	private static Genome child(Genome father, Genome mother, SplittableRandom random) {
		return Breeding.child(father, mother, CrossoverSettings.DEFAULT, MutationRates.NONE, random);
	}

	@Test
	void monohybridGivesThreeToOne() {
		// Rr × Rr → 赤 3 : 白 1
		Genome parent = g("Rybd-SLlPn-000000/rybd-SLlPn-000000");
		SplittableRandom random = new SplittableRandom(1);
		int red = 0;
		for (int i = 0; i < N; i++) {
			if (Phenotype.of(child(parent, parent, random)).hasRed()) red++;
		}
		assertEquals(0.75, red / (double) N, 0.01);
	}

	@Test
	void depthGivesOneTwoOne() {
		// Dd × Dd → 濃い 1 : ふつう 2 : 淡い 1
		Genome parent = g("rybD-SLlPn-000000/rybd-SLlPn-000000");
		SplittableRandom random = new SplittableRandom(2);
		int[] counts = new int[3];
		for (int i = 0; i < N; i++) {
			counts[Phenotype.of(child(parent, parent, random)).depth().ordinal()]++;
		}
		assertEquals(0.25, counts[0] / (double) N, 0.01);
		assertEquals(0.50, counts[1] / (double) N, 0.01);
		assertEquals(0.25, counts[2] / (double) N, 0.01);
	}

	@Test
	void separateChromosomesGiveNineThreeThreeOne() {
		// 赤（色の染色体）と八重（形の染色体）は別の染色体：RrSs × RrSs → 9 : 3 : 3 : 1
		Genome parent = g("Rybd-SLlPn-000000/rybd-sLlPn-000000");
		SplittableRandom random = new SplittableRandom(3);
		int[] counts = new int[4];
		for (int i = 0; i < N; i++) {
			Phenotype p = Phenotype.of(child(parent, parent, random));
			counts[(p.hasRed() ? 0 : 2) + (p.form() == Form.SINGLE ? 0 : 1)]++;
		}
		assertEquals(9 / 16.0, counts[0] / (double) N, 0.01);
		assertEquals(3 / 16.0, counts[1] / (double) N, 0.01);
		assertEquals(3 / 16.0, counts[2] / (double) N, 0.01);
		assertEquals(1 / 16.0, counts[3] / (double) N, 0.01);
	}

	@Test
	void nearGenesStayTogether() {
		// 親の2組が RYBD と rybd。子に渡る1組で、赤と黄（隣）、赤と青（2つ先）、赤と濃さ（両端）が分かれる割合を見る。
		// 間1つごとに 15%：分かれるのは (1 − 0.7^d) ÷ 2 で、15%・25.5%・32.9%（設計書 4.3）
		Genome parent = g("RYBD-SLlPn-000000/rybd-SLlPn-000000");
		SplittableRandom random = new SplittableRandom(4);
		int[] split = new int[4];
		for (int i = 0; i < N; i++) {
			Haplotype h = Crossover.gamete(parent, CrossoverSettings.DEFAULT, random);
			if (h.get(Locus.RED) != h.get(Locus.YELLOW)) split[1]++;
			if (h.get(Locus.RED) != h.get(Locus.BLUE)) split[2]++;
			if (h.get(Locus.RED) != h.get(Locus.DEPTH)) split[3]++;
		}
		for (int d = 1; d <= 3; d++) {
			assertEquals(CrossoverSettings.DEFAULT.splitChance(d), split[d] / (double) N, 0.01, "gaps " + d);
		}
		assertEquals(0.15, CrossoverSettings.DEFAULT.splitChance(1), 1e-9);
		assertEquals(0.329, CrossoverSettings.DEFAULT.splitChance(3), 1e-3);
	}

	@Test
	void farGenesSplitMoreButNeverAboveHalf() {
		// 適応の染色体（6つ）：離れるほど分かれやすく、両端（暑さと丈夫さ）も分かれる。どれも 50% を超えない
		Genome parent = g("rybd-SLlPn-333333/rybd-SLlPn-000000");
		SplittableRandom random = new SplittableRandom(9);
		Locus[] adapt = {Locus.HEAT, Locus.COLD, Locus.DRY, Locus.WET, Locus.SHADE, Locus.HARDINESS};
		int[] split = new int[adapt.length];
		for (int i = 0; i < N; i++) {
			Haplotype h = Crossover.gamete(parent, CrossoverSettings.DEFAULT, random);
			for (int d = 1; d < adapt.length; d++) {
				if (h.get(adapt[0]) != h.get(adapt[d])) split[d]++;
			}
		}
		for (int d = 1; d < adapt.length; d++) {
			assertEquals(CrossoverSettings.DEFAULT.splitChance(d), split[d] / (double) N, 0.01, "gaps " + d);
			if (d > 1) assertTrue(split[d] > split[d - 1], "farther genes split more: " + d);
		}
	}

	@Test
	void halfRateMakesEveryGeneIndependent() {
		// 交叉の確率 0.5 なら、隣どうしも両端も半々で分かれる
		Genome parent = g("RYBD-SLlPn-000000/rybd-SLlPn-000000");
		SplittableRandom random = new SplittableRandom(10);
		CrossoverSettings half = new CrossoverSettings(0.5);
		int near = 0;
		int far = 0;
		for (int i = 0; i < N; i++) {
			Haplotype h = Crossover.gamete(parent, half, random);
			if (h.get(Locus.RED) != h.get(Locus.YELLOW)) near++;
			if (h.get(Locus.RED) != h.get(Locus.DEPTH)) far++;
		}
		assertEquals(0.5, near / (double) N, 0.01);
		assertEquals(0.5, far / (double) N, 0.01);
		assertEquals(0.5, new CrossoverSettings(0.9).gapRate(), "rate is capped at 0.5");
	}

	@Test
	void noCrossoverKeepsWholeChromosomes() {
		Genome parent = g("RYBD-SLlPn-333333/rybd-sllpn-000000");
		SplittableRandom random = new SplittableRandom(5);
		CrossoverSettings none = new CrossoverSettings(0);
		for (int i = 0; i < 1000; i++) {
			Haplotype h = Crossover.gamete(parent, none, random);
			String text = GenomeNotation.format(h);
			String[] parts = text.split("-");
			assertTrue(parts[0].equals("RYBD") || parts[0].equals("rybd"), text);
			assertTrue(parts[1].equals("SLlPn") || parts[1].equals("sllpn"), text);
			assertTrue(parts[2].equals("333333") || parts[2].equals("000000"), text);
		}
	}

	@Test
	void pureParentsGiveTheSameChild() {
		Genome pure = g("RYbD-sLLpn-123012");
		SplittableRandom random = new SplittableRandom(7);
		for (int i = 0; i < 200; i++) {
			assertEquals(pure, child(pure, pure, random));
		}
	}

	@Test
	void selfingMakesMoreLociPure() {
		// 全部の見た目の遺伝子が違う株を自家受粉でくり返すと、純系の所が増える（設計書 4.3）
		Genome start = g("RYBD-SLLPn-000000/rybd-sllpn-000000");
		SplittableRandom random = new SplittableRandom(8);
		double firstAverage = 0;
		double lastAverage = 0;
		int lines = 400;
		for (int line = 0; line < lines; line++) {
			Genome current = start;
			for (int gen = 0; gen < 6; gen++) {
				current = child(current, current, random);
				if (gen == 0) firstAverage += pureCount(current);
			}
			lastAverage += pureCount(current);
		}
		firstAverage /= lines;
		lastAverage /= lines;
		// 1世代目は 8つのうち半分くらい、6世代目にはほとんど純系
		assertEquals(4.0, firstAverage, 0.4);
		assertTrue(lastAverage > 7.5, "pure loci after 6 selfings: " + lastAverage);
	}

	private static int pureCount(Genome genome) {
		int n = 0;
		for (Locus locus : Locus.values()) {
			if (locus.isAppearance() && locus != Locus.SPECIAL && genome.isPure(locus)) n++;
		}
		return n;
	}
}
