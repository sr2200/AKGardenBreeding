package com.akf.garden.core.fitness;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.5.3 の種の数。 */
class FitnessEffectTest {
	private static void assertRange(int fitness, int min, int max) {
		SplittableRandom random = new SplittableRandom(1);
		boolean seenMin = false, seenMax = false;
		for (int i = 0; i < 1000; i++) {
			int n = FitnessEffect.seedCount(fitness, random);
			assertTrue(n >= min && n <= max, "fitness " + fitness + " gave " + n);
			seenMin |= n == min;
			seenMax |= n == max;
		}
		assertTrue(seenMin && seenMax, "fitness " + fitness + " does not reach both ends");
	}

	@Test
	void seedCountByFitness() {
		assertRange(100, 2, 3);
		assertRange(80, 2, 3);
		assertRange(79, 1, 2);
		assertRange(FitnessEffect.NEUTRAL, 1, 2);
		assertRange(50, 1, 2);
		assertRange(49, 0, 1);
		assertRange(20, 0, 1);
		assertEquals(0, FitnessEffect.seedCount(19, new SplittableRandom(1)));
		assertEquals(0, FitnessEffect.seedCount(0, new SplittableRandom(1)));
	}
}
