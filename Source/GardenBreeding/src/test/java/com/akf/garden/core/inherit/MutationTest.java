package com.akf.garden.core.inherit;

import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Special;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.Locus;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.4・12.2「変異の倍率が上限を超えないこと」。 */
class MutationTest {
	@Test
	void boostByFitnessAndFertilizer() {
		MutationBoost boost = MutationBoost.DEFAULT;
		assertEquals(1, boost.multiplier(80, false));
		assertEquals(1, boost.multiplier(50, false));
		assertEquals(2, boost.multiplier(49, false));
		assertEquals(2, boost.multiplier(30, false));
		assertEquals(3, boost.multiplier(29, false));
		assertEquals(3, boost.multiplier(60, true));
		// 2 × 3 = 6、3 × 3 = 9 は上限の 5 になる
		assertEquals(5, boost.multiplier(40, true));
		assertEquals(5, boost.multiplier(25, true));
	}

	@Test
	void boostNeverExceedsTheCap() {
		MutationBoost boost = new MutationBoost(4, 10, 10, 5);
		for (int fitness = 0; fitness <= 100; fitness++) {
			assertTrue(boost.multiplier(fitness, true) <= 5);
			assertTrue(boost.multiplier(fitness, false) <= 5);
			assertTrue(boost.multiplier(fitness, false) >= 1);
		}
	}

	@Test
	void scaledRatesStayProbabilities() {
		MutationRates r = new MutationRates(0.5, 0.5, 0.5).scaled(5);
		assertEquals(1, r.flip());
		assertEquals(1, r.drift());
		assertEquals(1, r.rare());
	}

	@Test
	void noRatesNoChange() {
		Haplotype h = GenomeNotation.parseHaplotype("RyBd-SlLpn-012301");
		SplittableRandom random = new SplittableRandom(1);
		for (int i = 0; i < 500; i++) {
			assertEquals(h, Mutation.apply(h, MutationRates.NONE, random));
		}
	}

	@Test
	void flipTurnsEveryAppearanceGeneAndMarksIt() {
		Haplotype h = GenomeNotation.parseHaplotype("RyBd-SlLpn-012301");
		Haplotype m = Mutation.apply(h, new MutationRates(1, 0, 0), new SplittableRandom(2));
		assertEquals("r*Y*b*D*-s*L*l*P*n-012301", GenomeNotation.format(m));
	}

	@Test
	void driftStaysInRange() {
		Haplotype h = GenomeNotation.parseHaplotype("rybd-SLlPn-030303");
		SplittableRandom random = new SplittableRandom(3);
		for (int i = 0; i < 500; i++) {
			Haplotype m = Mutation.apply(h, new MutationRates(0, 1, 0), random);
			assertEquals(1, m.get(Locus.HEAT));
			assertEquals(2, m.get(Locus.COLD));
			assertTrue(m.isMarked(Locus.HEAT));
			assertTrue(m.isMarked(Locus.HARDINESS));
			assertFalse(m.isMarked(Locus.RED));
		}
	}

	@Test
	void rareGeneAppearsOnlyFromNone() {
		SplittableRandom random = new SplittableRandom(4);
		Haplotype none = GenomeNotation.parseHaplotype("rybd-SLlPn-000000");
		int rainbow = 0;
		for (int i = 0; i < 2000; i++) {
			Haplotype m = Mutation.apply(none, new MutationRates(0, 0, 1), random);
			int v = m.get(Locus.SPECIAL);
			assertNotEquals(Locus.SPECIAL_NONE, v);
			assertTrue(m.isMarked(Locus.SPECIAL));
			if (v == Locus.SPECIAL_RAINBOW) rainbow++;
		}
		assertEquals(0.5, rainbow / 2000.0, 0.05);
		Haplotype glow = GenomeNotation.parseHaplotype("rybd-SLlPLu-000000");
		assertEquals(glow, Mutation.apply(glow, new MutationRates(0, 0, 1), random));
	}

	@Test
	void rareGeneIsInheritedLikeOthers() {
		// 一度出た G は、ほかの遺伝子と同じように子に受け継がれる（設計書 4.2.1）
		Genome withRainbow = GenomeNotation.parseGenome("rybd-SLlPG-000000");
		Genome plain = GenomeNotation.parseGenome("rybd-SLlPn-000000");
		SplittableRandom random = new SplittableRandom(5);
		for (int i = 0; i < 200; i++) {
			Genome child = Breeding.child(withRainbow, plain, CrossoverSettings.DEFAULT, MutationRates.NONE, random);
			assertEquals(Special.RAINBOW, Phenotype.of(child).special());
		}
	}

	@Test
	void marksTravelWithTheGene() {
		// 印の付いた r* を持つ親（見た目は赤のまま）から、rr の孫が出ると変わり咲きになる（設計書 4.4.1）
		Genome carrier = GenomeNotation.parseGenome("r*ybd-SLlPn-000000/Rybd-SLlPn-000000");
		assertFalse(Phenotype.isSport(carrier));
		SplittableRandom random = new SplittableRandom(6);
		int sports = 0;
		int white = 0;
		for (int i = 0; i < 4000; i++) {
			Genome child = Breeding.child(carrier, carrier, CrossoverSettings.DEFAULT, MutationRates.NONE, random);
			if (!Phenotype.of(child).hasRed()) {
				white++;
				assertTrue(Phenotype.isSport(child));
			}
			if (Phenotype.isSport(child)) sports++;
		}
		assertEquals(white, sports);
		assertEquals(0.25, white / 4000.0, 0.03);
	}

	@Test
	void defaultRatesMatchTheDesign() {
		assertEquals(0.005, MutationRates.DEFAULT.flip());
		assertEquals(0.02, MutationRates.DEFAULT.drift());
		assertEquals(0.0005, MutationRates.DEFAULT.rare());
	}
}
