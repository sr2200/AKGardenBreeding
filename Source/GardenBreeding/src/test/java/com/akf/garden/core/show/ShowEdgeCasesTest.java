package com.akf.garden.core.show;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.genome.GenomeNotation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 7.3・7.4.1・11.4：品評会の点数・お題の抽選・依頼のお題の、端の値と壊れた入力。 */
class ShowEdgeCasesTest {
	private static final ColorMap COLORS = ColorMap.DEFAULT;

	private static ShowScoring.GardenFlower flower(String variety, String color, int fitness, boolean pure) {
		return new ShowScoring.GardenFlower(variety, color, fitness, pure, null, false);
	}

	// ---- 一株の部

	@Test
	void singleIsNeverOutsideZeroToHundred() {
		Phenotype small = Phenotype.of(GenomeNotation.parseGenome("rybd-Sllpn-000000/rybd-SllPn-000000"));
		ShowScoring.Plant worst = new ShowScoring.Plant(small, false, -5, -40, false);
		int score = ShowScoring.single(worst);
		assertTrue(score >= 0 && score <= 100, "score " + score);
		assertEquals(ShowScoring.single(new ShowScoring.Plant(small, false, 0, 0, false)), score, "negative inputs count as 0");
		Phenotype best = Phenotype.of(GenomeNotation.parseGenome("RYBd-sLLpG-333333/RYBd-sLLpLu-333333"));
		assertEquals(100, ShowScoring.single(new ShowScoring.Plant(best, true, 999, 999, true)));
	}

	// ---- 庭の部

	@Test
	void gardenWithOnlyWitheredFlowersIsZero() {
		assertEquals(0, ShowScoring.garden(List.of(), 50, COLORS));
	}

	@Test
	void manyWitheredFlowersDoNotGoBelowZero() {
		List<ShowScoring.GardenFlower> blooms = List.of(flower("tulip/red/deep/single/medium/plain/none", "red", 90, true));
		assertEquals(0, ShowScoring.garden(blooms, 1000, COLORS));
		int none = ShowScoring.garden(blooms, 0, COLORS);
		assertEquals(none, ShowScoring.garden(blooms, -3, COLORS), "a negative count is not a bonus");
	}

	@Test
	void aBigVariedGardenStaysAtOrBelowHundred() {
		String[] colors = {"red", "orange", "yellow", "green", "blue", "purple", "white", "pink"};
		List<ShowScoring.GardenFlower> blooms = new ArrayList<>();
		for (int i = 0; i < 40; i++) {
			String c = colors[i % colors.length];
			blooms.add(new ShowScoring.GardenFlower("tulip/" + c + "/deep/single/medium/plain/none/" + i, c, 100, true, "ak_garden:n" + i, true));
		}
		int score = ShowScoring.garden(blooms, 0, COLORS);
		assertTrue(score > 0 && score <= 100, "score " + score);
	}

	/** 同じ色が何本あっても、色の組は増えない。 */
	@Test
	void harmonyCountsColorsNotFlowers() {
		assertEquals(0, ShowScoring.harmoniousPairs(Set.of("red"), COLORS));
		assertEquals(0, ShowScoring.harmoniousPairs(Set.of(), COLORS));
		assertEquals(0, ShowScoring.harmoniousPairs(Set.of("white", "red"), COLORS), "white is not counted");
	}

	@Test
	void themeIsClampedAndRounded() {
		assertEquals(0, ShowScoring.theme(-50, -50, false));
		assertEquals(100, ShowScoring.theme(200, 200, true));
		assertEquals(Math.round(0.7 * 33 + 0.2 * 33), ShowScoring.theme(33, 33, false));
	}

	@Test
	void divisionById() {
		for (ShowScoring.Division d : ShowScoring.Division.values()) assertSame(d, ShowScoring.Division.byId(d.id()));
		assertNull(ShowScoring.Division.byId("nope"));
		assertNull(ShowScoring.Division.byId(null));
	}

	// ---- お題の抽選

	private record T(String id, int difficulty) {
	}

	private static T pick(List<T> themes, int show, String last, long seed) {
		return ThemePicker.pick(themes, T::difficulty, T::id, show, last, new SplittableRandom(seed));
	}

	@Test
	void maxDifficultyByShow() {
		assertEquals(1, ThemePicker.maxDifficulty(0));
		assertEquals(1, ThemePicker.maxDifficulty(2));
		assertEquals(2, ThemePicker.maxDifficulty(3));
		assertEquals(2, ThemePicker.maxDifficulty(5));
		assertEquals(3, ThemePicker.maxDifficulty(6));
		assertEquals(3, ThemePicker.maxDifficulty(1000));
	}

	@Test
	void noThemesGiveNull() {
		assertNull(pick(List.of(), 0, null, 1));
	}

	/** お題が1つだけで、それが前の回と同じでも、それを選ぶ（止まらない）。 */
	@Test
	void onlyThemeIsPickedEvenIfItWasLast() {
		List<T> one = List.of(new T("a", 1));
		for (long s = 0; s < 20; s++) assertEquals("a", pick(one, 0, "a", s).id());
	}

	/** 選べる難しさのお題が無ければ、難しいお題からでも選ぶ。その時も前の回と同じものは避ける。 */
	@Test
	void allTooHardFallsBackButStillAvoidsTheLast() {
		List<T> hard = List.of(new T("x", 3), new T("y", 3));
		for (long s = 0; s < 50; s++) assertEquals("y", pick(hard, 0, "x", s).id());
	}

	/** 前の回のお題だけが選べる難しさの時は、ほかの（難しい）お題に替える。 */
	@Test
	void onlyEasyThemeWasLast() {
		List<T> themes = List.of(new T("easy", 1), new T("hard", 3));
		for (long s = 0; s < 50; s++) assertEquals("hard", pick(themes, 0, "easy", s).id());
	}

	@Test
	void everyFittingThemeCanBePicked() {
		List<T> themes = List.of(new T("a", 1), new T("b", 1), new T("c", 2), new T("d", 3));
		Set<String> seen = new HashSet<>();
		for (long s = 0; s < 200; s++) seen.add(pick(themes, 4, null, s).id());
		assertEquals(Set.of("a", "b", "c"), seen);
	}

	// ---- 依頼のお題の読み取り

	@Test
	void wishParseRejectsBrokenText() {
		assertNull(FlowerWish.parse(""));
		assertNull(FlowerWish.parse(";;;"));
		assertNull(FlowerWish.parse("strain=;color=red"));
		assertNull(FlowerWish.parse("strain=tulip;color="));
		assertNull(FlowerWish.parse("strain=tulip"));
		assertNull(FlowerWish.parse("strain=tulip;color=red;adapt="));
		assertNull(FlowerWish.parse("strain=tulip;color=red;DOUBLE"), "words are case sensitive");
		assertNull(FlowerWish.parse("strain=tulip;color=red;double=true"));
	}

	@Test
	void wishParseIsLenient() {
		assertEquals(new FlowerWish("tulip", "red", true, false, false, null), FlowerWish.parse("strain=tulip;;color=red;double;"),
				"empty parts are skipped");
		assertEquals(new FlowerWish("tulip", "red", true, false, false, null), FlowerWish.parse("double;color=red;strain=tulip"),
				"order does not matter");
		assertEquals(new FlowerWish("rose", "red", false, false, false, null), FlowerWish.parse("strain=tulip;color=red;strain=rose"),
				"the last value wins");
	}

	@Test
	void everyAdaptationRoundTrips() {
		for (Adaptation a : Adaptation.values()) {
			FlowerWish w = new FlowerWish("bell", "blue", false, true, true, a);
			assertEquals(w, FlowerWish.parse(w.format()));
		}
	}

	/** 適応の条件は、適応の遺伝子の2組の足し算が強い（{@link FlowerWish#STRONG}）以上の時だけ合う。 */
	@Test
	void adaptationNeedsTheStrongSum() {
		FlowerWish wish = new FlowerWish("tulip", "red", false, false, false, Adaptation.HEAT);
		assertFalse(wish.accepts("tulip", "red", GenomeNotation.parseGenome("RybD-SLlPn-100000")), "heat 1+1");
		assertTrue(wish.accepts("tulip", "red", GenomeNotation.parseGenome("RybD-SLlPn-300000")), "heat 3+3");
		assertFalse(wish.accepts("rose", "red", GenomeNotation.parseGenome("RybD-SLlPn-300000")), "another strain");
	}
}
