package com.akf.garden.core.fitness;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LifespanTest {
	@Test
	void rollsPerDayFollowRandomTickSpeed() {
		// 既定の randomTickSpeed 3：1日に 24000 × 3 ÷ 4096 ≒ 17.6 回 → 4日で 70.3 → 71
		assertEquals(71, Lifespan.rolls(4, 3));
		assertEquals(18, Lifespan.rolls(1, 3));
		// 速くすると、同じ日数でも数は増える（日数はそのまま）
		assertEquals(704, Lifespan.rolls(4, 30));
	}

	@Test
	void noLifespanWhenOffOrNoTicks() {
		assertEquals(0, Lifespan.rolls(0, 3));
		assertEquals(0, Lifespan.rolls(4, 0));
		assertEquals(0, Lifespan.rolls(-1, 3));
		// 1日に 6回足らず（24000 ÷ 4096 ≒ 5.9）でも、切り上げる
		assertEquals(6, Lifespan.rolls(1, 1));
	}

	@Test
	void shiftSpreadsByUpToOneAndAHalfDays() {
		// 4日 ±1.5日：2.5日で 43.9 → 44、5.5日で 96.7 → 97
		assertEquals(44, Lifespan.rolls(4, -1500, 3));
		assertEquals(97, Lifespan.rolls(4, 1500, 3));
		assertEquals(71, Lifespan.rolls(4, 0, 3));
		// 前の版で決まった ±1日のずれも、そのまま効く（3日で 52.7 → 53）
		assertEquals(53, Lifespan.rolls(4, -1000, 3));
		// 幅より大きいずれは ±1.5日に収める
		assertEquals(44, Lifespan.rolls(4, -5000, 3));
		// 1日 -1.5日でも、半日より短くはしない（0.5日で 8.8 → 9）
		assertEquals(9, Lifespan.rolls(1, -1500, 3));
		// 寿命なしは、ずれがあっても寿命なし
		assertEquals(0, Lifespan.rolls(0, 1000, 3));
	}

	@Test
	void reachedOnlyWithLimit() {
		assertFalse(Lifespan.reached(1000, 0));
		assertFalse(Lifespan.reached(70, 71));
		assertTrue(Lifespan.reached(71, 71));
		assertTrue(Lifespan.reached(72, 71));
	}
}
