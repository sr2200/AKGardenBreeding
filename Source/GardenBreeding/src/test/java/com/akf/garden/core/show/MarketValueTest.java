package com.akf.garden.core.show;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 市場で売る時の倍率（設計書 11.3）。 */
class MarketValueTest {
	private static final double EPS = 1e-9;

	@Test
	void cutFlowerGrowsWithRarity() {
		assertEquals(1.0, MarketValue.cutFlower(0, false), EPS);
		assertEquals(4.9, MarketValue.cutFlower(13, false), EPS); // blue double: 8 + 5
		assertEquals(10.0, MarketValue.cutFlower(Rarity.MAX, false), EPS);
		assertEquals(10.0, MarketValue.cutFlower(99, false), EPS); // cut at the maximum rarity
		assertEquals(1.0, MarketValue.cutFlower(-3, false), EPS);
	}

	@Test
	void registeredIsWorthHalfAgainMore() {
		assertEquals(1.5, MarketValue.cutFlower(0, true), EPS);
		assertEquals(4.9 * 1.5, MarketValue.cutFlower(13, true), EPS);
		assertEquals(MarketValue.plant(13, 10, false) * 1.5, MarketValue.plant(13, 10, true), EPS);
	}

	@Test
	void plantsGainLittleByLittleWithGenerations() {
		assertEquals(MarketValue.cutFlower(13, false), MarketValue.plant(13, 0, false), EPS);
		assertEquals(4.9 * 1.2, MarketValue.plant(13, 10, false), EPS);
		double previous = 0;
		for (int g = 0; g <= MarketValue.MAX_GENERATIONS; g++) {
			double v = MarketValue.plant(5, g, false);
			assertTrue(v > previous, "generation " + g + " is not worth more");
			previous = v;
		}
		assertEquals(MarketValue.plant(5, MarketValue.MAX_GENERATIONS, false), MarketValue.plant(5, 200, false), EPS); // 1.5x at most
		assertEquals(2.5 * 1.5, MarketValue.plant(5, 200, false), EPS);
	}

	@Test
	void highestRatioStaysWithinTradeExpansionsLimit() {
		assertTrue(MarketValue.plant(Rarity.MAX, 1000, true) <= 100.0); // ItemValuation.MAX_RATIO
	}
}
