package com.akf.garden.core.show;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 7.3・8.2：賞の基準点を設定で変えた時。 */
class RibbonTest {
	@Test
	void defaultThresholdsMatchTheEnum() {
		Ribbon.Thresholds t = Ribbon.Thresholds.DEFAULT;
		for (int score = 0; score <= 100; score += 5) {
			for (int varieties : new int[] {0, 35, 500}) {
				assertEquals(Ribbon.of(score, Ribbon.raise(varieties)), t.of(score, varieties));
			}
		}
	}

	@Test
	void customThresholds() {
		Ribbon.Thresholds easy = new Ribbon.Thresholds(50, 30, 10, 10, 0);
		assertEquals(Ribbon.GOLD, easy.of(50, 1000));
		assertEquals(Ribbon.BRONZE, easy.of(10, 0));
		assertEquals(Ribbon.EFFORT, easy.of(9, 0));
	}
}
