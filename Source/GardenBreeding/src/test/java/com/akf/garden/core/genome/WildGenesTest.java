package com.akf.garden.core.genome;

import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.fitness.FitnessClass;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.2.3 の野生の花の遺伝子。 */
class WildGenesTest {
	private static final Haplotype ORANGE = GenomeNotation.parseHaplotype("RYbD-SLlPn-000000");
	private static final Environment DESERT = new Environment(6, 0, 5, 0, 6);

	@Test
	void looksLikeTheWildFlower() {
		SplittableRandom random = new SplittableRandom(7);
		Phenotype shown = Phenotype.of(Genome.homozygous(ORANGE));
		for (int i = 0; i < 200; i++) {
			Phenotype p = Phenotype.of(WildGenes.create(ORANGE, DESERT, 1, 0.35, random));
			assertEquals(shown.pigments(), p.pigments());
			assertEquals(shown.depth(), p.depth());
			assertEquals(shown.form(), p.form());
			assertEquals(shown.pattern(), p.pattern());
		}
	}

	@Test
	void fitsWhereItGrew() {
		SplittableRandom random = new SplittableRandom(11);
		for (Environment env : new Environment[]{DESERT, Environment.MILD, new Environment(0, 5, 0, 2, 4)}) {
			int good = 0;
			for (int i = 0; i < 200; i++) {
				Genome g = WildGenes.create(ORANGE, env, 1, 0.35, random);
				for (Adaptation a : Adaptation.values()) {
					assertTrue(Math.abs(g.sum(a.locus()) - env.need(a)) <= 1, a + " in " + env + ": " + g);
				}
				assertEquals(2, g.sum(Locus.HARDINESS));
				FitnessClass c = FitnessClass.of(FitnessCalculator.calculate(g, env, 0).value());
				assertTrue(c == FitnessClass.GOOD || c == FitnessClass.FAIR, g + " in " + env);
				if (c == FitnessClass.GOOD) good++;
				assertFalse(g.hasMarks());
			}
			assertTrue(good > 120, "only " + good + " of 200 wild flowers fit well in " + env);
		}
	}

	@Test
	void hiddenRecessivesAppearSometimes() {
		SplittableRandom random = new SplittableRandom(13);
		int carriers = 0;
		for (int i = 0; i < 400; i++) {
			if (!WildGenes.create(ORANGE, Environment.MILD, 1, 0.35, random).isPure(Locus.RED)) carriers++;
		}
		assertTrue(carriers > 80 && carriers < 200, "carriers " + carriers);
		for (int i = 0; i < 50; i++) assertTrue(WildGenes.create(ORANGE, Environment.MILD, 1, 0, random).isPure(Locus.RED));
	}
}
