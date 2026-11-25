package com.akf.garden.core.fitness;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.5.5 の土地の品種（「〇〇育ち」）。 */
class LandStreakTest {
	private static final String SNOW = "minecraft:snowy_plains";

	@Test
	void countsGenerationsInTheSameBiome() {
		LandStreak s = LandStreak.bloomedIn(null, SNOW);
		assertEquals(new LandStreak(SNOW, 1, 1), s);
		s = LandStreak.bloomedIn(s, SNOW);
		s = LandStreak.bloomedIn(s, SNOW);
		assertEquals(3, s.visible());
		assertEquals(new LandStreak("minecraft:plains", 1, 1), LandStreak.bloomedIn(s, "minecraft:plains"));
	}

	@Test
	void landVarietyNeedsVisibleAndTotalGenerationsAndFitness() {
		assertFalse(new LandStreak(SNOW, 3, 3).isLandVariety(90));
		assertTrue(new LandStreak(SNOW, 3, 5).isLandVariety(80));
		assertFalse(new LandStreak(SNOW, 3, 5).isLandVariety(79));
		// 苗床（裏の世代）だけでは付かない
		assertFalse(new LandStreak(SNOW, 2, 12).isLandVariety(90));
		assertTrue(new LandStreak(SNOW, 3, 3).plusHidden(2).isLandVariety(90));
	}

	@Test
	void lastBloomMustBeInTheStreakBiome() {
		assertTrue(new LastBloom(SNOW, 85, new LandStreak(SNOW, 4, 6)).isLandVariety());
		assertFalse(new LastBloom("minecraft:plains", 85, new LandStreak(SNOW, 4, 6)).isLandVariety());
		assertFalse(new LastBloom(SNOW, 85, null).isLandVariety());
	}

	@Test
	void neededCanBeChanged() {
		LandStreak s = new LandStreak(SNOW, 2, 2);
		assertFalse(s.isLandVariety(90));
		assertTrue(s.isLandVariety(90, new LandStreak.Needed(2, 2, 90)));
		assertFalse(s.isLandVariety(89, new LandStreak.Needed(2, 2, 90)));
		assertEquals(5, new LandStreak.Needed(5, 1, 80).total(), "total is not below visible");
	}
}
