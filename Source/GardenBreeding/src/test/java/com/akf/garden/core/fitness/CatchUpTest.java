package com.akf.garden.core.fitness;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 5.1.6 の、離れている間に来たはずのランダムティックの数。 */
class CatchUpTest {
	@Test
	void countsRandomTicksFromElapsedTime() {
		Random random = new Random(1);
		// 既定の randomTickSpeed 3：4096 ティックで 3 回
		assertEquals(3, CatchUp.rolls(4096, 3, 256, random));
		assertEquals(30, CatchUp.rolls(40960, 3, 256, random));
		assertEquals(0, CatchUp.rolls(0, 3, 256, random));
		assertEquals(0, CatchUp.rolls(-5, 3, 256, random));
		assertEquals(0, CatchUp.rolls(100000, 0, 256, random));
	}

	@Test
	void capsAtMax() {
		Random random = new Random(2);
		// ゲームの 10 日（240000 ティック）は約 176 回、100 日なら上限の 256 回
		int tenDays = CatchUp.rolls(240000, 3, 256, random);
		assertTrue(tenDays >= 175 && tenDays <= 176, "was " + tenDays);
		assertEquals(256, CatchUp.rolls(2_400_000, 3, 256, random));
		assertEquals(256, CatchUp.rolls(Long.MAX_VALUE, 1000, 256, random));
	}

	@Test
	void restIsAddedByChance() {
		Random random = new Random(3);
		// 2048 ティック × 3 = 1.5 回：平均が 1.5 回に近い
		int sum = 0;
		for (int i = 0; i < 10000; i++) sum += CatchUp.rolls(2048, 3, 256, random);
		assertEquals(1.5, sum / 10000.0, 0.05);
	}
}
