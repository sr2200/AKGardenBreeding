package com.akf.garden.core.show;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.show.BouquetScoring.Flower;
import com.akf.garden.core.show.BouquetScoring.Style;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 5.10・11.3：花束の組み合わせの種類と点、値付け。 */
class BouquetScoringTest {
	private static Flower f(String key) {
		return new Flower(VarietyKey.parse(key), null, false);
	}

	private static final String RED = "tulip/red/normal/single/medium/plain/none";
	private static final String RED_DAISY = "daisy/red/deep/single/medium/plain/none";
	private static final String ORANGE = "tulip/orange/normal/single/medium/plain/none";
	private static final String YELLOW = "tulip/yellow/normal/single/medium/plain/none";
	private static final String BLUE = "tulip/blue/normal/single/medium/plain/none";
	private static final String GREEN = "tulip/green/normal/single/medium/plain/none";
	private static final String WHITE = "tulip/white/normal/single/medium/plain/none";

	@Test
	void styles() {
		ColorMap c = ColorMap.DEFAULT;
		assertEquals(Style.UNIFORM, BouquetScoring.style(List.of(f(RED), f(RED), f(RED)), c));
		assertEquals(Style.MONO, BouquetScoring.style(List.of(f(RED), f(RED_DAISY), f(RED)), c));
		assertEquals(Style.RAINBOW, BouquetScoring.style(List.of(f(RED), f(YELLOW), f(BLUE), f(GREEN)), c));
		// 赤と橙は同系色（色相の差が 60° 以内）。白は数えない
		assertEquals(Style.HARMONY, BouquetScoring.style(List.of(f(RED), f(ORANGE), f(WHITE)), c));
		// 橙と青は補色（150〜210°）
		assertEquals(Style.HARMONY, BouquetScoring.style(List.of(f(ORANGE), f(BLUE), f(BLUE)), c));
		// 赤と緑（色相の差 約 89°）は調和しない
		assertEquals(Style.MIXED, BouquetScoring.style(List.of(f(RED), f(GREEN), f(GREEN)), c));
		// 赤と青は同系色でも補色でもない
		assertEquals(Style.MIXED, BouquetScoring.style(List.of(f(RED), f(BLUE), f(BLUE)), c));
		// 白と赤だけ（色のある色が1つ）は調和にならない
		assertEquals(Style.MIXED, BouquetScoring.style(List.of(f(RED), f(WHITE), f(WHITE)), c));
		assertEquals(Style.MIXED, BouquetScoring.style(List.of(), c));
	}

	@Test
	void score() {
		ColorMap c = ColorMap.DEFAULT;
		assertEquals(0, BouquetScoring.score(List.of(), c));
		// そろい 20、3本 0、珍しさ 0（赤・ふつう・一重・中輪・無地）
		assertEquals(20, BouquetScoring.score(List.of(f(RED), f(RED), f(RED)), c));
		// 5本で 10
		assertEquals(30, BouquetScoring.score(List.of(f(RED), f(RED), f(RED), f(RED), f(RED)), c));
		// 大輪の八重 2本：(2+2)×2 = 8。珍しさの平均は (5+5+0)/3 = 3。調和でない（赤と青）
		String big = "tulip/blue/normal/double/large/plain/none";
		int blueRarity = BouquetScoring.rarity(VarietyKey.parse(big), c);
		assertEquals(8 + 5, blueRarity);
		int expected = 8 + (blueRarity * 2) / 3;
		assertEquals(expected, BouquetScoring.score(List.of(f(big), f(big), f(RED)), c));
		// 名前付き品種 2種で 10、登録品種で 10
		List<Flower> named = List.of(new Flower(VarietyKey.parse(RED), "a", true), new Flower(VarietyKey.parse(RED), "b", false), f(RED));
		assertEquals(20 + 10 + 10, BouquetScoring.score(named, c));
	}

	@Test
	void scoreIsCapped() {
		String best = "tulip/purple/pale/double/large/picotee/rainbow_glow";
		Flower one = new Flower(VarietyKey.parse(best), "x", true);
		int s = BouquetScoring.score(List.of(one, one, one, one, one), ColorMap.DEFAULT);
		assertEquals(10 + 20 + 30 + 5 + 10 + 10, s);
		assertTrue(s <= 100);
	}

	@Test
	void marketValue() {
		double[] factors = {1.0, 2.0, 3.0};
		assertEquals(6.0, MarketValue.bouquet(factors, 0), 1e-9);
		assertEquals(9.0, MarketValue.bouquet(factors, 100), 1e-9);
		assertEquals(9.0, MarketValue.bouquet(factors, 300), 1e-9);
	}
}
