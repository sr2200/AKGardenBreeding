package com.akf.garden.core.fitness;

import com.akf.garden.core.appearance.Traits.Size;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.5.3 の適合度の効き方。 */
class FitnessEffectTest {
	private static void assertRange(int fitness, int penalty, int min, int max) {
		SplittableRandom random = new SplittableRandom(1);
		boolean seenMin = false, seenMax = false;
		for (int i = 0; i < 1000; i++) {
			int n = FitnessEffect.seedCount(fitness, penalty, random);
			assertTrue(n >= min && n <= max, "fitness " + fitness + " gave " + n);
			seenMin |= n == min;
			seenMax |= n == max;
		}
		assertTrue(seenMin && seenMax, "fitness " + fitness + " does not reach both ends");
	}

	@Test
	void seedCountByFitness() {
		assertRange(100, 0, 2, 3);
		assertRange(80, 0, 2, 3);
		assertRange(79, 0, 1, 2);
		assertRange(FitnessEffect.NEUTRAL, 0, 1, 2);
		assertRange(50, 0, 1, 2);
		assertRange(49, 0, 0, 1);
		assertRange(20, 0, 0, 1);
		assertEquals(0, FitnessEffect.seedCount(19, new SplittableRandom(1)));
		assertEquals(0, FitnessEffect.seedCount(0, new SplittableRandom(1)));
	}

	@Test
	void inbreedingTakesOneSeed() {
		assertRange(100, 1, 1, 2);
		assertRange(65, 1, 0, 1);
		assertEquals(0, FitnessEffect.seedCount(30, 1, new SplittableRandom(1)));
	}

	@Test
	void growthSpeedByFitness() {
		assertEquals(1.5, FitnessEffect.growthMultiplier(80));
		assertEquals(1.0, FitnessEffect.growthMultiplier(50));
		assertEquals(0.5, FitnessEffect.growthMultiplier(20));
		assertEquals(0.25, FitnessEffect.growthMultiplier(19));
	}

	@Test
	void onlyVeryPoorFlowersFailToBloom() {
		SplittableRandom random = new SplittableRandom(3);
		boolean failed = false, bloomed = false;
		for (int i = 0; i < 200; i++) {
			assertFalse(FitnessEffect.failsToBloom(20, random));
			if (FitnessEffect.failsToBloom(10, random)) failed = true;
			else bloomed = true;
		}
		assertTrue(failed && bloomed);
	}

	@Test
	void bloomSizeMovesAtMostOneStep() {
		SplittableRandom random = new SplittableRandom(5);
		Set<Size> good = EnumSet.noneOf(Size.class);
		Set<Size> tough = EnumSet.noneOf(Size.class);
		for (int i = 0; i < 300; i++) {
			assertEquals(Size.MEDIUM, FitnessEffect.bloomSize(Size.MEDIUM, 60, 2, random));
			good.add(FitnessEffect.bloomSize(Size.MEDIUM, 90, 2, random));
			tough.add(FitnessEffect.bloomSize(Size.MEDIUM, 60, FitnessEffect.TOUGH_HARDINESS, random));
			assertEquals(Size.LARGE, FitnessEffect.bloomSize(Size.LARGE, 90, 2, random));
			assertEquals(Size.SMALL, FitnessEffect.bloomSize(Size.SMALL, 60, 6, random));
		}
		assertEquals(EnumSet.of(Size.MEDIUM, Size.LARGE), good);
		assertEquals(EnumSet.of(Size.SMALL, Size.MEDIUM), tough);
	}

	@Test
	void colourIsBrightWhenSuitedAndDullWhenNot() {
		int red = 0xC03030;
		assertEquals(red, FitnessEffect.tint(red, 60));
		assertTrue(saturation(FitnessEffect.tint(red, 90)) > saturation(red));
		assertTrue(saturation(FitnessEffect.tint(red, 30)) < saturation(red));
		assertTrue(saturation(FitnessEffect.tint(red, 10)) < saturation(FitnessEffect.tint(red, 30)));
		assertEquals(0xFFFFFF, FitnessEffect.tint(0xFFFFFF, 90));
	}

	private static int saturation(int rgb) {
		int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
		return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
	}

	@Test
	void effectStrength() {
		assertEquals(1.5, FitnessEffect.growthMultiplier(90, 1));
		assertEquals(1.0, FitnessEffect.growthMultiplier(90, 0));
		assertEquals(0.625, FitnessEffect.growthMultiplier(10, 0.5));
		java.util.SplittableRandom random = new java.util.SplittableRandom(3);
		for (int i = 0; i < 200; i++) {
			int n = FitnessEffect.seedCount(5, 0, 0, random);
			assertTrue(n >= 1 && n <= 2, "with no effect even a very unfit flower gives 1-2 seeds");
		}
	}
}
