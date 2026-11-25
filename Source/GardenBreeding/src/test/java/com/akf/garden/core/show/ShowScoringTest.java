package com.akf.garden.core.show;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.genome.GenomeNotation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 7.3・7.4.1・12.2：品評会の点数とお題の抽選。 */
class ShowScoringTest {
	private static Phenotype look(String genome) {
		return Phenotype.of(GenomeNotation.parseGenome(genome));
	}

	@Test
	void singlePlant() {
		// 赤・中輪・一重・無地（野生の花そのまま）、純系、世代 0、適合度 0
		ShowScoring.Plant wild = new ShowScoring.Plant(look("RybD-SLlPn-000000"), true, 0, 0, false);
		assertEquals(10 + 15, ShowScoring.single(wild));
		// 紫（色素2つ）・大輪・八重・覆輪、純系、10世代、適合度 90、登録品種
		ShowScoring.Plant best = new ShowScoring.Plant(look("RyBD-sLLpn-000000"), true, 12, 90, true);
		int rarity = Rarity.of(best.look());
		assertEquals(8 + 4 + 5 + 5, rarity);
		assertEquals(Math.min(100, 20 + 10 + rarity + 15 + 10 + 9 + 5), ShowScoring.single(best));
	}

	@Test
	void rarityIsCapped() {
		assertEquals(Rarity.MAX, Rarity.of(look("RYBd-sllpG-000000/RYBd-sllpLu-000000")));
	}

	@Test
	void garden() {
		assertEquals(0, ShowScoring.garden(List.of(), 0, ColorMap.DEFAULT));
		ShowScoring.GardenFlower red = new ShowScoring.GardenFlower("tulip/red/deep/single/medium/plain/none", "red", 90, true, null, false);
		ShowScoring.GardenFlower orange = new ShowScoring.GardenFlower("tulip/orange/deep/single/medium/plain/none", "orange", 90, true,
				"ak_garden:x", true);
		int one = ShowScoring.garden(List.of(red, red), 0, ColorMap.DEFAULT);
		int two = ShowScoring.garden(List.of(red, orange), 0, ColorMap.DEFAULT);
		assertTrue(two > one, two + " <= " + one);
		assertEquals(one - 4, ShowScoring.garden(List.of(red, red), 2, ColorMap.DEFAULT));
		// 赤と橙は同系色
		assertEquals(1, ShowScoring.harmoniousPairs(Set.of("red", "orange"), ColorMap.DEFAULT));
		assertEquals(0, ShowScoring.harmoniousPairs(Set.of("white", "brown"), ColorMap.DEFAULT));
	}

	@Test
	void theme() {
		assertEquals(100, ShowScoring.theme(100, 100, true));
		assertEquals(70 + 18, ShowScoring.theme(100, 90, false));
		assertEquals(10, ShowScoring.theme(0, 0, true));
	}

	@Test
	void ribbons() {
		assertEquals(Ribbon.GOLD, Ribbon.of(75, 0));
		assertEquals(Ribbon.SILVER, Ribbon.of(75, 5));
		assertEquals(Ribbon.BRONZE, Ribbon.of(40, 0));
		assertEquals(Ribbon.EFFORT, Ribbon.of(0, 0));
		assertEquals(0, Ribbon.raise(9));
		assertEquals(3, Ribbon.raise(35));
		assertEquals(Ribbon.MAX_RAISE, Ribbon.raise(10_000));
	}

	private record T(String id, int difficulty) {
	}

	@Test
	void themePicker() {
		List<T> themes = List.of(new T("a", 1), new T("b", 1), new T("c", 3));
		SplittableRandom random = new SplittableRandom(3);
		for (int i = 0; i < 50; i++) {
			T t = ThemePicker.pick(themes, T::difficulty, T::id, 0, "a", random);
			assertEquals("b", t.id(), "early shows pick only easy themes and avoid the last one");
		}
		boolean hard = false;
		for (int i = 0; i < 200 && !hard; i++) hard = ThemePicker.pick(themes, T::difficulty, T::id, 10, null, random).id().equals("c");
		assertTrue(hard);
		assertNull(ThemePicker.pick(List.<T>of(), T::difficulty, T::id, 0, null, random));
		assertEquals(1, ThemePicker.maxDifficulty(2));
		assertEquals(2, ThemePicker.maxDifficulty(3));
		assertEquals(3, ThemePicker.maxDifficulty(6));
	}
}
